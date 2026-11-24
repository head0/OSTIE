package ostie.core.map

import ostie.core.grid.LatLon

/** What a map file says about itself in its header. */
data class MapInfo(
    val minZoom: Int,
    val maxZoom: Int,
    val southWest: LatLon,
    val northEast: LatLon,
    /** Vector tiles, drawn with OSTIE's own style; otherwise images, drawn as they are (F-24). */
    val vector: Boolean = true,
)

/** OSTIE reads maps in one format only: PMTiles version 3 (D-09). */
object MapFile {
    /** Number of bytes [isPmtiles] needs from the start of a file. */
    const val HEADER_BYTES = 8

    /** Size of the full PMTiles v3 header, read by [info]. */
    const val FULL_HEADER_BYTES = 127

    private val MAGIC = "PMTiles".encodeToByteArray()
    private const val VERSION: Byte = 3
    private const val VECTOR_TILES = 1

    /**
     * True if `header` starts like a PMTiles version 3 file. Checked before copying a file the
     * user opened: Android offers OSTIE for any file of unknown type, so most will not be maps.
     */
    fun isPmtiles(header: ByteArray): Boolean =
        header.size >= HEADER_BYTES &&
            MAGIC.indices.all { header[it] == MAGIC[it] } &&
            header[MAGIC.size] == VERSION

    /**
     * Zoom range and area covered, read from the header, or `null` if this is not a PMTiles v3
     * header. Used to open the map on the area it covers. Layout: PMTiles v3 specification,
     * little-endian, coordinates in degrees × 10⁷.
     */
    fun info(header: ByteArray): MapInfo? {
        if (header.size < FULL_HEADER_BYTES || !isPmtiles(header)) return null

        fun degrees(offset: Int): Double = int32(header, offset) / 10_000_000.0
        return MapInfo(
            minZoom = header[100].toInt() and 0xFF,
            maxZoom = header[101].toInt() and 0xFF,
            southWest = LatLon(degrees(106).coerceIn(-90.0, 90.0), degrees(102).coerceIn(-180.0, 180.0)),
            northEast = LatLon(degrees(114).coerceIn(-90.0, 90.0), degrees(110).coerceIn(-180.0, 180.0)),
            vector = header[99].toInt() == VECTOR_TILES,
        )
    }

    private fun int32(
        bytes: ByteArray,
        offset: Int,
    ): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
}
