package ostie.core.map

import ostie.core.grid.LatLon
import java.io.ByteArrayInputStream
import java.util.zip.GZIPInputStream
import javax.imageio.ImageIO
import kotlin.math.floor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * A relief file as the maps repository builds it, read with the shared code of [Relief] the way
 * the app does (`ReliefFile.kt`): only the file access and the PNG decoding are the JVM's here.
 *
 * `kneiff.relief.pmtiles` is the summit of Kneiff, the highest point of Luxembourg (560 m): four
 * tiles, zooms 12 to 15, of the relief file built from the national LiDAR terrain model (D-31).
 * Made in the maps repository (`fixtures-elevation.json`, region `kneiff-lidar`) with `elevation.py`, then
 * `relief.py`, then `pmtiles extract --bbox=6.0365,50.1573,6.0377,50.1581 --minzoom=12`.
 */
class ReliefFixtureTest {
    private val file = checkNotNull(javaClass.getResourceAsStream("/kneiff.relief.pmtiles")).readBytes()
    private val header = checkNotNull(Relief.header(file.copyOf(MapFile.FULL_HEADER_BYTES)))
    private val root = directory(header.rootOffset, header.rootLength)

    private fun directory(
        offset: Long,
        length: Int,
    ): List<Relief.Entry> {
        val packed = file.copyOfRange(offset.toInt(), offset.toInt() + length)
        val bytes = if (header.gzipDirectories) GZIPInputStream(ByteArrayInputStream(packed)).readBytes() else packed
        return Relief.directory(bytes)
    }

    private fun pixel(
        zoom: Int,
        px: Int,
        py: Int,
    ): Double? {
        val size = Relief.TILE_SIZE
        val id = Relief.tileId(zoom, px / size, py / size)
        var entry = Relief.find(root, id) ?: return null
        if (entry.runLength == 0) {
            val leaf = directory(header.leafOffset + entry.offset, entry.length)
            entry = Relief.find(leaf, id)?.takeIf { it.runLength > 0 } ?: return null
        }
        val start = (header.tileOffset + entry.offset).toInt()
        val image = ImageIO.read(ByteArrayInputStream(file, start, entry.length))
        val rgb = image.getRGB(px % size, py % size)
        return Relief.meters((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)
    }

    /** Between the centres of the four nearest pixels, as `docs/formats/relief-file.md` says. */
    private fun elevation(
        place: LatLon,
        zoom: Int,
    ): Double? {
        val (x, y) = Relief.tilePosition(place, zoom)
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

    @Test
    fun D31_readsTheHeaderOfABuiltFile() {
        assertEquals(REGION_ZOOM, header.minZoom)
        assertEquals(FINEST_ZOOM, header.maxZoom)
        assertEquals(4, root.size)
    }

    @Test
    fun D31_theSummitOfKneiffIsWithinTwoMetresOfItsPublishedAltitude() {
        val read = assertNotNull(elevation(KNEIFF, FINEST_ZOOM))
        assertEquals(PUBLISHED_METERS, read, 2.0)
        // The value the maps repository's own check reads in the same file (`check.py relief`).
        assertEquals(READ_BY_THE_BUILD, read, 0.01)
    }

    @Test
    fun D31_atTheZoomOfAReadyMadeRegionTheSummitReadsALittleLow() {
        // 25 m pixels average the ground they cover: still within a few metres on this broad summit.
        val read = assertNotNull(elevation(KNEIFF, REGION_ZOOM))
        assertEquals(READ_BY_THE_BUILD_AT_REGION_ZOOM, read, 0.01)
        assertEquals(PUBLISHED_METERS, read, 5.0)
    }

    @Test
    fun D31_outsideTheFileThereIsNoAltitude() {
        assertEquals(null, elevation(LatLon(49.6, 6.13), FINEST_ZOOM))
    }

    private companion object {
        // OpenStreetMap node "Kneiff", natural=peak, ele=560 (Protomaps build of 08/12/2026).
        val KNEIFF = LatLon(50.15773, 6.03709)
        const val PUBLISHED_METERS = 560.0
        const val FINEST_ZOOM = 15
        const val REGION_ZOOM = 12
        const val READ_BY_THE_BUILD = 558.25
        const val READ_BY_THE_BUILD_AT_REGION_ZOOM = 557.98
    }
}
