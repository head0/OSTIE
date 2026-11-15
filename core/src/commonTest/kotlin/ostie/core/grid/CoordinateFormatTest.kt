package ostie.core.grid

import ostie.core.search.Search
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CoordinateFormatTest {
    private val luxembourgCity = LatLon(49.6116, 6.1319)

    @Test
    fun F23_threeFormats() {
        assertEquals("32U KV 92814 99399", CoordinateFormat.MGRS.format(luxembourgCity))
        assertEquals("49.61160, 6.13190", CoordinateFormat.DECIMAL.format(luxembourgCity))
        assertEquals("49°36'41.76\"N 6°07'54.84\"E", CoordinateFormat.DMS.format(luxembourgCity))
    }

    @Test
    fun F23_southAndWest() {
        val p = LatLon(-33.5, -70.25)
        assertEquals("-33.50000, -70.25000", CoordinateFormat.DECIMAL.format(p))
        assertEquals("33°30'00.00\"S 70°15'00.00\"W", CoordinateFormat.DMS.format(p))
    }

    @Test
    fun F23_roundingNeverShowsSixtySeconds() {
        assertEquals("50°00'00.00\"N 6°00'00.00\"E", CoordinateFormat.DMS.format(LatLon(49.9999999, 5.9999999)))
    }

    @Test
    fun F23_noMgrsNearThePoles() {
        assertEquals("89.00000, 10.00000", CoordinateFormat.MGRS.format(LatLon(89.0, 10.0)))
    }

    @Test
    fun F23_theThreeFormatsDesignateTheSamePlace() {
        val places =
            listOf(luxembourgCity, LatLon(43.29651, 5.36978), LatLon(-33.92487, 18.42406), LatLon(48.39, -4.486))
        for (p in places) {
            for (format in listOf(CoordinateFormat.DECIMAL, CoordinateFormat.DMS)) {
                val back = Search.readLatLon(format.format(p))
                assertNotNull(back, "'${format.format(p)}' is not read back")
                val d = UtmProjection.distanceMeters(p, back)
                assertTrue(d < 1.0, "$format of $p is $d m away")
            }
            // MGRS names the one-metre square by its south-west corner: up to 1.42 m from a point inside it.
            val d = UtmProjection.distanceMeters(p, Mgrs.parse(CoordinateFormat.MGRS.format(p)).toLatLon())
            assertTrue(d < 1.5, "MGRS of $p is $d m away")
        }
    }
}
