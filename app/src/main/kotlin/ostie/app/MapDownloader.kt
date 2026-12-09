package ostie.app

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ostie.core.map.Catalogue
import ostie.core.map.CatalogueEntry
import ostie.core.map.CatalogueFile
import ostie.core.map.MapCatalogue
import ostie.core.map.MapPart
import ostie.core.map.MapSettings
import ostie.core.map.parts
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Gets region maps from the catalogue (D-23). The only part of the app that uses the network,
 * and only when the user opens the map chooser: nothing else is sent.
 */
class MapDownloader(
    private val context: Context,
    private val maps: MapFiles,
    /** Android is asked how a download goes only while OSTIE is on screen (audit, finding 4). */
    private val onScreen: OnScreen,
) {
    enum class Result { INSTALLED, FAILED, CHECKSUM_MISMATCH, CANCELLED }

    /** The catalogue, or `null` without a connection or if the file is not a catalogue. */
    suspend fun catalogue(url: String = MapSettings.CATALOGUE_URL): Catalogue? =
        withContext(Dispatchers.IO) {
            try {
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                try {
                    if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
                    MapCatalogue.parse(connection.inputStream.bufferedReader().use { it.readText() })
                } finally {
                    connection.disconnect()
                }
            } catch (e: IOException) {
                null
            } catch (e: IllegalArgumentException) {
                null
            }
        }

    /**
     * What a download came to. When the map itself is installed (`INSTALLED`), `missing` names the
     * other files ([MapPart]) that did not arrive: the region works without them and the Maps screen
     * offers to fetch them.
     */
    class Outcome(
        val result: Result,
        val missing: List<String> = emptyList(),
    )

    /**
     * Downloads a region map, checks it against the catalogue's checksum and installs it, then the
     * names, relief and contours that go with it (F-21, D-19, D-31).
     * Android's download manager does the transfer: progress in the notifications, resumes after
     * a network cut. `onProgress` gets 0..1, or `null` while the size is unknown or the file is checked.
     */
    suspend fun download(
        entry: CatalogueEntry,
        onProgress: (Float?) -> Unit,
    ): Outcome {
        val map = fetch(entry.name, entry.file, entry.url, entry.sha256, onProgress)
        if (map.failure != null) return Outcome(map.failure)
        val stem = withContext(Dispatchers.IO) { maps.install(map.file, entry) }
        if (stem == null) {
            map.file.delete()
            return Outcome(Result.FAILED)
        }
        // The map works without the other files: one that fails is reported, not fatal.
        return Outcome(Result.INSTALLED, fetchParts(entry.name, stem, entry.parts() - MapPart.MAP, onProgress))
    }

    /** Fetches only `parts` for the map `stem` (what a region is missing); returns those that did not arrive. */
    suspend fun fetchParts(
        name: String,
        stem: String,
        parts: Map<String, CatalogueFile>,
        onProgress: (Float?) -> Unit,
    ): List<String> =
        ostie.core.map.fetchParts(parts) { part, file ->
            val fetched = fetch(name, file.file, file.url, file.sha256, onProgress)
            if (fetched.failure == null) withContext(Dispatchers.IO) { maps.installPart(stem, part, fetched.file) }
            fetched.failure == null
        }

    private class Fetched(
        val file: File,
        val failure: Result?,
    )

    /** Downloads one file into the app's storage and checks it; `failure` is `null` when it is there and right. */
    private suspend fun fetch(
        title: String,
        fileName: String,
        url: String,
        sha256: String,
        onProgress: (Float?) -> Unit,
    ): Fetched {
        val manager = context.getSystemService(DownloadManager::class.java)
        val relativePath = "downloads/$fileName"
        val target = File(context.getExternalFilesDir(null), relativePath)
        target.delete()
        val request =
            DownloadManager
                .Request(Uri.parse(url))
                .setTitle(title)
                .setDescription(context.getString(R.string.app_name))
                .setDestinationInExternalFilesDir(context, null, relativePath)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
        val id = manager.enqueue(request)
        var failure: Result? = null
        try {
            // Stopped, OSTIE asks nothing; back on screen, it looks where the download is and goes on.
            onScreen.poll(POLL_MS, "Download of $fileName") {
                val status = withContext(Dispatchers.IO) { status(manager, id) }
                when (status?.state) {
                    null -> failure = Result.CANCELLED
                    DownloadManager.STATUS_FAILED -> failure = Result.FAILED
                    DownloadManager.STATUS_SUCCESSFUL -> {}
                    else -> onProgress(if (status.total > 0) status.done.toFloat() / status.total else null)
                }
                failure != null || status?.state == DownloadManager.STATUS_SUCCESSFUL
            }
        } catch (e: CancellationException) {
            manager.remove(id)
            throw e
        }
        failure?.let { return Fetched(target, it) }
        onProgress(null)
        return withContext(Dispatchers.IO) {
            if (checksum(target).equals(sha256, ignoreCase = true)) {
                Fetched(target, null)
            } else {
                target.delete()
                Fetched(target, Result.CHECKSUM_MISMATCH)
            }
        }
    }

    private class Status(
        val state: Int,
        val done: Long,
        val total: Long,
    )

    /** `null` if the download is gone, e.g. cancelled from the notification. */
    private fun status(
        manager: DownloadManager,
        id: Long,
    ): Status? =
        manager.query(DownloadManager.Query().setFilterById(id)).use { c ->
            if (!c.moveToFirst()) return null
            Status(
                state = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
            )
        }

    private fun checksum(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(1 shl 16)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val TIMEOUT_MS = 15_000
        const val POLL_MS = 500L
    }
}
