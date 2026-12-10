package ostie.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import ostie.core.map.MbTiles
import ostie.core.map.MbTiles.Problem
import java.io.File
import java.io.IOException
import kotlin.coroutines.coroutineContext

/**
 * Converts an MBTiles file the user opened (C7b, D-54, ADR 0005) into a PMTiles file, installed as
 * one more map on top. The file is copied first, since the platform's SQLite reads only a file of
 * its own; its tiles are then read one at a time and written straight to disk, never held whole.
 * Whatever happens, the copy and the half-written map are deleted.
 */
class MbTilesImport(
    private val context: Context,
    private val maps: MapFiles,
) {
    /** The name the file goes by, for the progress line. */
    fun displayName(uri: Uri): String? = query(uri, OpenableColumns.DISPLAY_NAME)?.removeSuffix(".mbtiles")

    /** Converts and installs; `null` when installed, else why not. `onProgress` gets 0..1, on the main thread. */
    suspend fun import(
        uri: Uri,
        onProgress: (Float) -> Unit,
    ): Problem? =
        withContext(Dispatchers.IO) {
            val dir = File(context.getExternalFilesDir(null), "downloads").apply { mkdirs() }
            val copy = File(dir, "incoming.mbtiles")
            val data = File(dir, "incoming.tiles")
            val target = File(dir, "incoming.part")
            val leftovers =
                listOf(copy, data, target) + listOf("-journal", "-wal", "-shm").map { File(dir, copy.name + it) }
            try {
                val size = query(uri, OpenableColumns.SIZE)?.toLongOrNull()
                // The copy, then the map, about as big: room for both, and some to spare.
                if (size != null && maps.freeBytes() < 2 * size + SPARE_BYTES) return@withContext Problem.NO_SPACE
                val input = context.contentResolver.openInputStream(uri) ?: return@withContext Problem.DAMAGED
                input.use {
                    it.copyTo(copy.outputStream().buffered()) { done ->
                        if (size !=
                            null
                        ) {
                            progress(onProgress, COPY_SHARE * done / size)
                        }
                    }
                }
                val name = MbTiles.name(convert(copy, data, target, onProgress)) ?: displayName(uri)
                if (maps.install(target, name) == MapFiles.InstallResult.INSTALLED) null else Problem.DAMAGED
            } catch (e: MbTiles.Refused) {
                e.problem
            } catch (e: SQLiteException) {
                // Not a database after all, or one cut short: SQLite says so when it reaches the damage.
                Problem.DAMAGED
            } catch (e: IOException) {
                if (maps.freeBytes() < SPARE_BYTES) Problem.NO_SPACE else Problem.DAMAGED
            } catch (e: SecurityException) {
                Problem.DAMAGED
            } finally {
                leftovers.forEach { it.delete() }
            }
        }

    /** Writes the map at [target]; returns the name the file gives itself, if any. */
    private suspend fun convert(
        copy: File,
        data: File,
        target: File,
        onProgress: (Float) -> Unit,
    ): String? =
        open(copy).use { db ->
            val tables =
                db.rawQuery("SELECT name FROM sqlite_master WHERE name IN ('tiles', 'metadata')", null).use { c ->
                    List(c.count) { c.moveToNext().let { c.getString(0) } }
                }
            if (!tables.containsAll(listOf("tiles", "metadata"))) throw MbTiles.Refused(Problem.NOT_MBTILES)
            val metadata = HashMap<String, String>()
            db.rawQuery("SELECT name, value FROM metadata", null).use { c ->
                while (c.moveToNext()) if (!c.isNull(0) && !c.isNull(1)) metadata[c.getString(0)] = c.getString(1)
            }
            val count =
                db.rawQuery("SELECT COUNT(*) FROM tiles", null).use { c ->
                    if (c.moveToFirst()) c.getLong(0) else 0
                }
            MbTiles.checkCount(count)
            val converter = MbTiles.Converter(metadata["format"])
            var done = 0
            data.outputStream().buffered().use { out ->
                db.rawQuery("SELECT zoom_level, tile_column, tile_row, tile_data FROM tiles", null).use { c ->
                    while (c.moveToNext()) {
                        coroutineContext.ensureActive()
                        val image = c.getBlob(3) ?: throw MbTiles.Refused(Problem.DAMAGED)
                        converter.type(image)
                        converter.add(c.getInt(0), c.getInt(1), c.getInt(2), image.size)
                        out.write(image)
                        if (++done % PROGRESS_EVERY ==
                            0
                        ) {
                            progress(onProgress, COPY_SHARE + (1 - COPY_SHARE) * done / count)
                        }
                    }
                }
            }
            val map = converter.finish(metadata["bounds"])
            writePmtiles(
                target,
                data,
                map.entries,
                map.tileType,
                map.minZoom,
                map.maxZoom,
                map.southWest,
                map.northEast,
                clustered = false,
            )
            metadata["name"]
        }

    // Read only, and a damaged file is reported, not deleted or repaired by SQLite's own handler.
    private fun open(file: File): SQLiteDatabase =
        SQLiteDatabase.openDatabase(
            file.path,
            null,
            SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
        ) { }

    private fun query(
        uri: Uri,
        column: String,
    ): String? =
        try {
            context.contentResolver.query(uri, arrayOf(column), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
            } ?: uri.lastPathSegment?.takeIf { column == OpenableColumns.DISPLAY_NAME }
        } catch (e: Exception) {
            null
        }

    private suspend fun progress(
        onProgress: (Float) -> Unit,
        value: Float,
    ) = withContext(Dispatchers.Main) { onProgress(value.coerceIn(0f, 1f)) }

    private suspend fun java.io.InputStream.copyTo(
        out: java.io.OutputStream,
        onCopied: suspend (Long) -> Unit,
    ) {
        out.use {
            val buffer = ByteArray(1 shl 16)
            var copied = 0L
            while (true) {
                coroutineContext.ensureActive()
                val n = read(buffer)
                if (n < 0) break
                it.write(buffer, 0, n)
                copied += n
                if (copied % (1 shl 22) < n) onCopied(copied)
            }
        }
    }

    private companion object {
        const val SPARE_BYTES = 50_000_000L
        const val COPY_SHARE = 0.3f
        const val PROGRESS_EVERY = 200
    }
}
