package ostie.core.map

import ostie.core.grid.LatLon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReliefTest {
    @Test
    fun D19_tilesAreNumberedLikePmtiles() {
        // Reference values from the PMTiles library.
        assertEquals(0L, Relief.tileId(0, 0, 0))
        val zoomOne = listOf(0 to 0, 0 to 1, 1 to 1, 1 to 0).map { (x, y) -> Relief.tileId(1, x, y) }
        assertEquals(listOf(1L, 2L, 3L, 4L), zoomOne)
        assertEquals(5L, Relief.tileId(2, 0, 0))
        assertEquals(19_367L, Relief.tileId(7, 66, 46))
        assertEquals(19_837_980L, Relief.tileId(12, 2110, 1493))
    }

    @Test
    fun A2_aDirectoryAnnouncingMoreLinesThanItHoldsIsRefusedBeforeAnyMemoryIsTaken() {
        // A damaged file says 2^31 lines in a few bytes: refused at once, not an out-of-memory crash.
        val bytes = listOf(0x80, 0x80, 0x80, 0x80, 0x08, 1, 2, 3).map { it.toByte() }.toByteArray()
        assertFailsWith<IllegalArgumentException> { Relief.directory(bytes) }
    }

    @Test
    fun D19_readsADirectory() {
        // Written by the PMTiles library: tiles 5, 6 to 8 (one image for three tiles), 20, and a leaf at 300.
        val bytes = listOf(4, 5, 1, 14, 152, 2, 1, 3, 1, 0, 100, 50, 70, 40, 1, 0, 0, 169, 70).map { it.toByte() }
        val entries = Relief.directory(bytes.toByteArray())
        val expected =
            listOf(
                Relief.Entry(5, 0, 100, 1),
                Relief.Entry(6, 100, 50, 3),
                Relief.Entry(20, 150, 70, 1),
                Relief.Entry(300, 9000, 40, 0),
            )
        assertEquals(expected, entries)
        assertEquals(expected[0], Relief.find(entries, 5))
        assertEquals(expected[1], Relief.find(entries, 8))
        assertNull(Relief.find(entries, 9))
        assertNull(Relief.find(entries, 4))
        assertEquals(expected[3], Relief.find(entries, 12_345), "a leaf directory covers everything after it")
    }

    @Test
    fun D19_aPlaceFallsInTheRightTile() {
        val (x, y) = Relief.tilePosition(LatLon(43.2965, 5.3698), 12)
        assertEquals(2109, x.toInt())
        assertEquals(1500, y.toInt())
    }

    @Test
    fun D19_pixelsGiveAltitudes() {
        assertEquals(0.0, Relief.meters(128, 0, 0))
        assertEquals(1909.25, Relief.meters(135, 117, 64))
        assertEquals(-10.5, Relief.meters(127, 245, 128))
    }

    @Test
    fun F19_heightGainAndLoss() {
        val climb = Terrain.climb(listOf(100.0, 102.0, 99.0, 150.0, 149.0, 151.0, 120.0, 180.0))
        assertEquals(110.0, climb.up)
        assertEquals(30.0, climb.down)
        assertEquals(Terrain.Climb(0.0, 0.0), Terrain.climb(emptyList()))
    }

    @Test
    fun F19_aHillInBetweenHidesTheOtherEnd() {
        assertTrue(Terrain.lineOfSight(listOf(100.0, 100.0, 100.0, 100.0, 100.0), 4000.0).visible)
        val hidden = Terrain.lineOfSight(listOf(100.0, 100.0, 140.0, 100.0, 100.0), 4000.0)
        assertFalse(hidden.visible)
        assertEquals(2000.0, hidden.blockedAtMeters)
        // From a summit, over the hill.
        assertTrue(Terrain.lineOfSight(listOf(300.0, 100.0, 140.0, 100.0, 100.0), 4000.0).visible)
    }

    @Test
    fun F19_theSeaHidesWhatIsFarEnough() {
        val sea = List(101) { 0.0 }
        assertTrue(Terrain.lineOfSight(sea, 5_000.0).visible)
        assertFalse(Terrain.lineOfSight(sea, 20_000.0).visible)
    }
}
