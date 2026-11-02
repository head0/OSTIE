package ostie.core.grid

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MgrsTest {
    /** Reference values computed with the `mgrs` library (Python, GeoTrans) on 02/11/2026. */
    private val vectors =
        listOf(
            LatLon(49.6116, 6.1319) to "32UKV9281499399", // Luxembourg City
            LatLon(49.75, 5.9) to "31UGR0889514871", // west of Luxembourg
            LatLon(49.5, 6.0001) to "32UKV8279987366", // just east of the 6° E meridian
            LatLon(49.5, 5.9999) to "31UGQ1720087366", // just west of it
            LatLon(48.8566, 2.3522) to "31UDQ5248211717", // Paris
            LatLon(43.2965, 5.3698) to "31TFH9223096468", // Marseille
            LatLon(-33.8688, 151.2093) to "56HLH3436850948", // Sydney
            LatLon(0.0001, 0.0001) to "31NAA6603200011",
            LatLon(64.1, -21.9) to "27WVM5613708467",
            LatLon(-0.5, -78.5) to "17MQV7826544681",
            LatLon(49.4, 6.6) to "32ULV2587574693",
            LatLon(50.18, 5.75) to "31UFR9633462264",
        )

    @Test
    fun F15_toMgrs() {
        for ((p, expected) in vectors) {
            assertEquals(expected, Mgrs.from(p).format().replace(" ", ""), "for $p")
        }
    }

    @Test
    fun F15_roundTripWithinOneMetre() {
        for ((p, text) in vectors) {
            val back = Mgrs.parse(text).toLatLon()
            val d = UtmProjection.distanceMeters(p, back)
            // Truncated to the metre: the error stays under 1.5 m.
            assertTrue(d < 1.5, "error of $d m for $text")
        }
    }

    @Test
    fun F15_readsCommonFormats() {
        val a = Mgrs.parse("32U KV 92814 99399")
        val b = Mgrs.parse("32ukv9281499399")
        assertEquals(a, b)
        val km = Mgrs.parse("32UKV9299")
        assertEquals(92_000, km.easting)
        assertEquals(99_000, km.northing)
    }

    @Test
    fun norwayException() {
        // Bergen is in 32V despite its longitude (5.3° E), which would put it in 31.
        assertEquals(32, UtmProjection.zoneOf(LatLon(60.39, 5.32)))
    }
}
