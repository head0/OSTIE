package ostie.core.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MapFileTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    /** A PMTiles v3 header with only the fields OSTIE reads filled in. */
    private fun header(
        minZoom: Int,
        maxZoom: Int,
        minLon: Double,
        minLat: Double,
        maxLon: Double,
        maxLat: Double,
    ): ByteArray {
        val h = ByteArray(MapFile.FULL_HEADER_BYTES)
        "PMTiles".encodeToByteArray().copyInto(h)
        h[7] = 3
        h[100] = minZoom.toByte()
        h[101] = maxZoom.toByte()

        fun put(
            offset: Int,
            degrees: Double,
        ) {
            val v = (degrees * 10_000_000).toInt()
            for (i in 0..3) h[offset + i] = (v shr (8 * i)).toByte()
        }
        put(102, minLon)
        put(106, minLat)
        put(110, maxLon)
        put(114, maxLat)
        return h
    }

    @Test
    fun F01_recognisesPmtilesVersion3() {
        val header = "PMTiles".encodeToByteArray() + bytes(3) + ByteArray(100)
        assertTrue(MapFile.isPmtiles(header))
    }

    @Test
    fun F01_rejectsOtherFiles() {
        // A PDF, an older PMTiles version, a file too short to tell.
        assertFalse(MapFile.isPmtiles("%PDF-1.7".encodeToByteArray()))
        assertFalse(MapFile.isPmtiles("PMTiles".encodeToByteArray() + bytes(2)))
        assertFalse(MapFile.isPmtiles("PMT".encodeToByteArray()))
    }

    @Test
    fun F01_readsAreaAndZoomsOfAMap() {
        // East and west of Greenwich: Luxembourg, then Normandy.
        val info = MapFile.info(header(0, 15, 5.60, 49.38, 6.60, 50.25))!!
        assertEquals(0, info.minZoom)
        assertEquals(15, info.maxZoom)
        assertEquals(49.38, info.southWest.lat, 1e-6)
        assertEquals(5.60, info.southWest.lon, 1e-6)
        assertEquals(50.25, info.northEast.lat, 1e-6)
        assertEquals(6.60, info.northEast.lon, 1e-6)

        val normandie = MapFile.info(header(0, 15, -1.97, 48.15, 1.85, 50.10))!!
        assertEquals(-1.97, normandie.southWest.lon, 1e-6)
    }

    @Test
    fun F01_noInfoForTruncatedOrForeignHeaders() {
        assertNull(MapFile.info(header(0, 15, 5.6, 49.4, 6.6, 50.3).copyOf(50)))
        assertNull(MapFile.info(ByteArray(MapFile.FULL_HEADER_BYTES)))
    }

    @Test
    fun A2_swappedCornersAreFramedInOrder() {
        // A map installed before block A2 can have them swapped; the map library crashes on those.
        val info = MapFile.info(header(0, 15, 6.60, 50.25, 5.60, 49.38))!!
        val (southWest, northEast) = assertNotNull(info.frame)
        assertEquals(49.38, southWest.lat, 1e-6)
        assertEquals(5.60, southWest.lon, 1e-6)
        assertEquals(50.25, northEast.lat, 1e-6)
        assertEquals(6.60, northEast.lon, 1e-6)
    }

    @Test
    fun A2_cornersThatMakeNoRectangleAreNotFramed() {
        // One point, or one line: the view centres on the map instead.
        assertNull(MapFile.info(header(0, 15, 6.0, 50.0, 6.0, 50.0))!!.frame)
        assertNull(MapFile.info(header(0, 15, 5.0, 50.0, 6.0, 50.0))!!.frame)
        assertEquals(50.0, MapFile.info(header(0, 15, 6.0, 50.0, 6.0, 50.0))!!.centre.lat, 1e-6)
    }
}
