package ostie.app

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import ostie.core.map.Catalogue
import ostie.core.map.CatalogueEntry
import ostie.core.map.MapCatalogue
import ostie.core.map.MapSettings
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
     * Downloads a region map, checks it against the catalogue's checksum and installs it.
     * Android's download manager does the transfer: progress in the notifications, resumes after
     * a network cut. `onProgress` gets 0..1, or `null` while the size is unknown or the file is checked.
     */
    suspend fun download(
        entry: CatalogueEntry,
        onProgress: (Float?) -> Unit,
    ): Result {
        val map = fetch(entry.name, entry.file, entry.url, entry.sha256, onProgress)
        if (map.failure != null) return map.failure
        val installed = withContext(Dispatchers.IO) { maps.install(map.file) == MapFiles.InstallResult.INSTALLED }
        if (!installed) {
            map.file.delete()
            return Result.FAILED
        }
        // The names of the region (F-21): small next to the map, and the map works without them.
        // shortcut: if this second download fails, names are missing until the region is downloaded again;
        // add a retry if it happens in the field.
        entry.names?.let { names ->
            val fetched = fetch(entry.name, names.file, names.url, names.sha256, onProgress)
            if (fetched.failure == null) withContext(Dispatchers.IO) { maps.installNames(fetched.file) }
        }
        // The relief of the region (D-19), same rule: the map works without it.
        entry.relief?.let { relief ->
            val fetched = fetch(entry.name, relief.file, relief.url, relief.sha256, onProgress)
            if (fetched.failure == null) withContext(Dispatchers.IO) { maps.installRelief(fetched.file) }
        }
        // The contour lines (D-31), same rule.
        entry.contours?.let { contours ->
            val fetched = fetch(entry.name, contours.file, contours.url, contours.sha256, onProgress)
            if (fetched.failure == null) withContext(Dispatchers.IO) { maps.installContours(fetched.file) }
        }
        return Result.INSTALLED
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
        try {
            while (true) {
                delay(POLL_MS)
                val status =
                    withContext(Dispatchers.IO) { status(manager, id) } ?: return Fetched(target, Result.CANCELLED)
                when (status.state) {
                    DownloadManager.STATUS_SUCCESSFUL -> break
                    DownloadManager.STATUS_FAILED -> return Fetched(target, Result.FAILED)
                    else -> onProgress(if (status.total > 0) status.done.toFloat() / status.total else null)
                }
            }
        } catch (e: CancellationException) {
            manager.remove(id)
            throw e
        }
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
