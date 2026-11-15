package ostie.core.grid

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

class BearingTest {
    private val luxembourgCity = LatLon(49.6116, 6.1319)

    private fun assertBearing(
        expected: Double,
        to: LatLon,
    ) {
        val found = UtmProjection.bearingDegrees(luxembourgCity, to)
        val gap = abs((found - expected + 540) % 360 - 180)
        assertTrue(gap < 0.5, "expected $expected°, found $found°")
    }

    @Test
    fun F04_cardinalDirections() {
        assertBearing(0.0, LatLon(49.7, 6.1319))
        assertBearing(180.0, LatLon(49.5, 6.1319))
        // One kilometre east or west: the bearing is a right angle to within the curve of the parallel.
        assertBearing(90.0, LatLon(49.6116, 6.1457))
        assertBearing(270.0, LatLon(49.6116, 6.1181))
    }

    @Test
    fun F04_longDistance() {
        // Luxembourg to Marseille (43.2965, 5.3698): 185° on a reference tool, about 705 km.
        val marseille = LatLon(43.2965, 5.3698)
        assertBearing(185.0, marseille)
        val km = UtmProjection.distanceMeters(luxembourgCity, marseille) / 1000
        assertTrue(km in 698.0..712.0, "found $km km")
    }
}
