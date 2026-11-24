package ostie.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import ostie.core.map.PmtilesWriter
import ostie.core.map.Relief
import ostie.core.map.Tile
import ostie.core.map.TileArea
import ostie.core.map.TileSource
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPOutputStream

/** The map sources the user added by their address (F-24), kept with the app's settings. */
class SourceStore(
    context: Context,
) {
    private val prefs = context.getSharedPreferences("ostie", Context.MODE_PRIVATE)

    fun all(): List<TileSource> =
        try {
            val list = JSONArray(prefs.getString(KEY, "[]"))
            List(
                list.length(),
            ) { i -> list.getJSONObject(i).let { TileSource(it.getString("name"), it.getString("url")) } }
        } catch (e: org.json.JSONException) {
            emptyList()
        }

    fun add(source: TileSource) = save(all().filter { it.name != source.name } + source)

    fun remove(source: TileSource) = save(all() - source)

    private fun save(sources: List<TileSource>) {
        val list = JSONArray()
        sources.forEach { list.put(JSONObject().put("name", it.name).put("url", it.template)) }
        prefs.edit().putString(KEY, list.toString()).apply()
    }

    private companion object {
        const val KEY = "map-sources"
    }
}

/**
 * Cuts an area out of a map source (F-25): downloads its tiles and packs them into one PMTiles
 * file, the same kind of file as any other map. The source sees which tiles are asked for,
 * nothing else; whether they may be kept is between the user and the provider (D-29).
 */
class AreaCutter(
    private val context: Context,
    private val maps: MapFiles,
) {
    enum class Result { INSTALLED, NOTHING, FAILED }

    /** Weight of one tile, from a few taken across the area at its most detailed zoom; `null` if none came. */
    suspend fun tileBytes(
        source: TileSource,
        area: TileArea,
    ): Long? =
        withContext(Dispatchers.IO) {
            val finest = area.copy(minZoom = area.maxZoom).tiles()
            val step = (finest.size / SAMPLES).coerceAtLeast(1)
            val sizes =
                finest
                    .filterIndexed {
                        i,
                        _,
                        ->
                        i % step == 0
                    }.take(SAMPLES)
                    .mapNotNull { fetch(source, it)?.size }
            if (sizes.isEmpty()) null else sizes.sum().toLong() / sizes.size
        }

    /** Downloads the area and makes it the region map. `onProgress` gets 0..1. */
    suspend fun cut(
        source: TileSource,
        area: TileArea,
        onProgress: (Float) -> Unit,
    ): Result =
        withContext(Dispatchers.IO) {
            val dir = File(context.getExternalFilesDir(null), "downloads").apply { mkdirs() }
            val data = File(dir, "area.tiles")
            val target = File(dir, "area.part")
            try {
                val tiles = area.tiles()
                val entries = ArrayList<Relief.Entry>(tiles.size)
                var type: Int? = null
                var offset = 0L
                data.outputStream().buffered().use { out ->
                    // A few at a time: fast enough, and gentle on the server.
                    for ((done, batch) in tiles.chunked(PARALLEL).withIndex()) {
                        val images = coroutineScope { batch.map { async { fetch(source, it) } }.awaitAll() }
                        for ((tile, image) in batch.zip(images)) {
                            // A missing tile, or an error page instead of an image: the map has a hole there.
                            val kind = image?.let(PmtilesWriter::imageType) ?: continue
                            if (type == null) type = kind
                            out.write(image)
                            entries += Relief.Entry(tile.id, offset, image.size, 1)
                            offset += image.size
                        }
                        withContext(Dispatchers.Main) { onProgress((done + 1) * PARALLEL / tiles.size.toFloat()) }
                    }
                }
                val tileType = type ?: return@withContext Result.NOTHING
                write(target, data, entries, area, tileType)
                if (maps.install(target) == MapFiles.InstallResult.INSTALLED) Result.INSTALLED else Result.FAILED
            } catch (e: IOException) {
                Result.FAILED
            } finally {
                data.delete()
                target.delete()
            }
        }

    /** Header, directories, then the tiles as they were downloaded. */
    private fun write(
        target: File,
        data: File,
        entries: List<Relief.Entry>,
        area: TileArea,
        tileType: Int,
    ) {
        var root = gzip(PmtilesWriter.directory(entries))
        val leaves = ByteArrayOutputStream()
        // Too many tiles for one directory at the head of the file: the root then lists smaller ones.
        if (root.size > PmtilesWriter.MAX_ROOT_BYTES) {
            val pointers =
                entries.chunked(LEAF_ENTRIES).map { chunk ->
                    val leaf = gzip(PmtilesWriter.directory(chunk))
                    Relief.Entry(chunk.first().tileId, leaves.size().toLong(), leaf.size, 0).also { leaves.write(leaf) }
                }
            root = gzip(PmtilesWriter.directory(pointers))
        }
        val metadata = gzip("{}".toByteArray())
        val layout =
            PmtilesWriter.Layout(
                rootLength = root.size,
                metadataLength = metadata.size,
                leavesLength = leaves.size().toLong(),
                tilesLength = data.length(),
                tileCount = entries.size.toLong(),
                tileType = tileType,
                minZoom = area.minZoom,
                maxZoom = area.maxZoom,
                southWest = area.southWest,
                northEast = area.northEast,
            )
        target.outputStream().buffered().use { out ->
            out.write(PmtilesWriter.header(layout))
            out.write(root)
            out.write(metadata)
            leaves.writeTo(out)
            data.inputStream().use { it.copyTo(out) }
        }
    }

    private fun gzip(bytes: ByteArray): ByteArray =
        ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(bytes) } }.toByteArray()

    /** One tile, or `null` when the server does not give it. */
    private fun fetch(
        source: TileSource,
        tile: Tile,
    ): ByteArray? =
        try {
            val connection = URL(source.url(tile.z, tile.x, tile.y)).openConnection() as HttpURLConnection
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            // Servers refuse clients that do not say what they are.
            connection.setRequestProperty("User-Agent", "OSTIE (offline map app)")
            try {
                if (connection.responseCode ==
                    HttpURLConnection.HTTP_OK
                ) {
                    connection.inputStream.use { it.readBytes() }
                } else {
                    null
                }
            } finally {
                connection.disconnect()
            }
        } catch (e: IOException) {
            null
        } catch (e: IllegalArgumentException) {
            // An address that is not one.
            null
        }

    private companion object {
        const val SAMPLES = 5
        const val PARALLEL = 6
        const val LEAF_ENTRIES = 4096
        const val TIMEOUT_MS = 15_000
    }
}
