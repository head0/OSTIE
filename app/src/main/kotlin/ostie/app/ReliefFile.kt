package ostie.app

import android.graphics.BitmapFactory
import ostie.core.grid.LatLon
import ostie.core.map.MapFile
import ostie.core.map.Relief
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.zip.GZIPInputStream
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.log2

/**
 * The relief file of the region map (D-19), read for its altitudes. The hillshade is drawn by
 * MapLibre from the same file. Format: `docs/formats/relief-file.md`.
 */
class ReliefFile private constructor(
    private val file: RandomAccessFile,
    private val header: Relief.Header,
    private val root: List<Relief.Entry>,
) : Closeable {
    private val leaves = HashMap<Long, List<Relief.Entry>>()

    // The tiles read last, decoded: moving the crosshair or measuring stays within a few tiles.
    private val tiles =
        object : LinkedHashMap<Long, FloatArray?>(CACHED_TILES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, FloatArray?>) = size > CACHED_TILES
        }

    /** Altitude in metres at `place`, or `null` outside the file. */
    fun elevation(
        place: LatLon,
        zoom: Int = header.maxZoom,
    ): Double? {
        val (x, y) = Relief.tilePosition(place, zoom)
        // Between the centres of the four nearest pixels.
        val px = x * Relief.TILE_SIZE - 0.5
        val py = y * Relief.TILE_SIZE - 0.5
        val x0 = floor(px).toInt()
        val y0 = floor(py).toInt()
        val fx = px - x0
        val fy = py - y0
        val a = pixel(zoom, x0, y0) ?: return null
        val b = pixel(zoom, x0 + 1, y0) ?: return null
        val c = pixel(zoom, x0, y0 + 1) ?: return null
        val d = pixel(zoom, x0 + 1, y0 + 1) ?: return null
        return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy
    }

    /**
     * Altitudes at `samples` regular steps from `from` to `to`, or `null` if part of the line is
     * outside the file. A long line is read at a lower zoom, so it never needs many tiles.
     */
    fun profile(
        from: LatLon,
        to: LatLon,
        samples: Int,
    ): List<Double>? {
        val (ax, ay) = Relief.tilePosition(from, header.maxZoom)
        val (bx, by) = Relief.tilePosition(to, header.maxZoom)
        val tilesAcross = hypot(bx - ax, by - ay)
        val coarser = if (tilesAcross > MAX_TILES_ACROSS) log2(tilesAcross / MAX_TILES_ACROSS).toInt() + 1 else 0
        val zoom = (header.maxZoom - coarser).coerceAtLeast(header.minZoom)
        return List(samples) { i ->
            val t = i.toDouble() / (samples - 1)
            // shortcut: straight on the map rather than on the globe; the same within a region.
            val place = LatLon(from.lat + (to.lat - from.lat) * t, from.lon + (to.lon - from.lon) * t)
            elevation(place, zoom) ?: return null
        }
    }

    private fun pixel(
        zoom: Int,
        px: Int,
        py: Int,
    ): Float? {
        val size = Relief.TILE_SIZE
        val side = (1 shl zoom) * size
        if (py < 0 || py >= side) return null
        val wrapped = Math.floorMod(px, side)
        val tile = tile(zoom, wrapped / size, py / size) ?: return null
        return tile[py % size * size + wrapped % size]
    }

    private fun tile(
        zoom: Int,
        x: Int,
        y: Int,
    ): FloatArray? {
        val id = Relief.tileId(zoom, x, y)
        if (tiles.containsKey(id)) return tiles[id]
        val decoded =
            try {
                read(id)?.let(::decode)
            } catch (e: IOException) {
                null
            } catch (e: RuntimeException) {
                // A damaged leaf directory, as in open(): no altitude there rather than a crash (audit, finding 11).
                null
            }
        tiles[id] = decoded
        return decoded
    }

    private fun read(tileId: Long): ByteArray? {
        var entry = Relief.find(root, tileId) ?: return null
        // shortcut: one level of leaf directories, what files of this size have; follow more if a file needs it.
        if (entry.runLength == 0) {
            val leaf =
                leaves.getOrPut(entry.offset) {
                    val packed = read(file, header.leafOffset + entry.offset, entry.length)
                    Relief.directory(inflate(packed, header.gzipDirectories))
                }
            entry = Relief.find(leaf, tileId)?.takeIf { it.runLength > 0 } ?: return null
        }
        return read(file, header.tileOffset + entry.offset, entry.length)
    }

    private fun decode(png: ByteArray): FloatArray? {
        val bitmap = BitmapFactory.decodeByteArray(png, 0, png.size) ?: return null
        val size = Relief.TILE_SIZE
        if (bitmap.width != size || bitmap.height != size) return null
        val pixels = IntArray(size * size)
        bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
        bitmap.recycle()
        return FloatArray(pixels.size) { i ->
            val p = pixels[i]
            Relief.meters((p shr 16) and 0xFF, (p shr 8) and 0xFF, p and 0xFF).toFloat()
        }
    }

    override fun close() = file.close()

    companion object {
        private const val CACHED_TILES = 24
        private const val MAX_TILES_ACROSS = 4.0

        // A tile or a directory is a few hundred kB at most; more means a damaged file.
        private const val MAX_READ_BYTES = 4 shl 20

        /** `null` if the file is not a relief file this version reads. */
        fun open(path: File): ReliefFile? =
            try {
                val file = RandomAccessFile(path, "r")
                val header = Relief.header(read(file, 0, MapFile.FULL_HEADER_BYTES))
                if (header == null) {
                    file.close()
                    null
                } else {
                    val root = read(file, header.rootOffset, header.rootLength)
                    ReliefFile(file, header, Relief.directory(inflate(root, header.gzipDirectories)))
                }
            } catch (e: IOException) {
                null
            } catch (e: RuntimeException) {
                // A damaged directory: no relief rather than a crash.
                null
            }

        private fun read(
            file: RandomAccessFile,
            offset: Long,
            length: Int,
        ): ByteArray {
            // Sizes come from the file: checked against it before any memory is taken (audit, finding 11).
            if (offset < 0 || length !in 0..MAX_READ_BYTES || offset > file.length() - length) {
                throw IOException("$length bytes at $offset: outside the relief file")
            }
            val bytes = ByteArray(length)
            file.seek(offset)
            file.readFully(bytes)
            return bytes
        }

        private fun inflate(
            bytes: ByteArray,
            gzip: Boolean,
        ): ByteArray = if (gzip) GZIPInputStream(bytes.inputStream()).use { it.readBytes() } else bytes
    }
}
