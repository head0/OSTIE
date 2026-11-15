package ostie.core.grid

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MeasureTest {
    private val luxembourgCity = LatLon(49.6116, 6.1319)

    @Test
    fun F19_aPointAtAGivenDistanceAndBearing() {
        for ((bearing, meters) in listOf(0.0 to 500.0, 90.0 to 10_000.0, 217.0 to 150_000.0, 359.0 to 1.0)) {
            val there = UtmProjection.destination(luxembourgCity, bearing, meters)
            val distance = UtmProjection.distanceMeters(luxembourgCity, there)
            val back = UtmProjection.bearingDegrees(luxembourgCity, there)
            assertTrue(abs(distance - meters) < meters * 0.001 + 0.01, "$meters m became $distance m")
            if (meters > 10) assertTrue(abs((back - bearing + 540) % 360 - 180) < 0.1, "$bearing° became $back°")
        }
    }

    @Test
    fun F19_ringsAreAtRoundDistances() {
        val steps = listOf(0.3 to 1.0, 1.0 to 1.0, 3.0 to 2.0, 7.0 to 5.0, 999.0 to 500.0, 1200.0 to 1000.0)
        for ((meters, step) in steps) assertEquals(step, RangeRings.step(meters), 1e-9)
    }

    @Test
    fun F19_aRingIsClosedAndAtItsDistance() {
        val ring = RangeRings.ring(luxembourgCity, 2000.0)
        assertEquals(73, ring.size)
        assertEquals(ring.first(), ring.last())
        for (p in ring) assertEquals(2000.0, UtmProjection.distanceMeters(luxembourgCity, p), 1.0)
    }
}
