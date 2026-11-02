package ostie.core.grid

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MgrsTest {

    /** Valeurs de référence calculées avec la bibliothèque `mgrs` (Python, GeoTrans) le 02/11/2026. */
    private val vectors = listOf(
        LatLon(49.6116, 6.1319) to "32UKV9281499399", // Luxembourg-Ville
        LatLon(49.75, 5.9) to "31UGR0889514871", // ouest du Luxembourg
        LatLon(49.5, 6.0001) to "32UKV8279987366", // juste à l'est du méridien 6° E
        LatLon(49.5, 5.9999) to "31UGQ1720087366", // juste à l'ouest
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
    fun conversionVersMgrs() {
        for ((p, expected) in vectors) {
            assertEquals(expected, Mgrs.from(p).format().replace(" ", ""), "pour $p")
        }
    }

    @Test
    fun allerRetourAuMetrePres() {
        for ((p, text) in vectors) {
            val back = Mgrs.parse(text).toLatLon()
            val d = UtmProjection.distanceMeters(p, back)
            // Troncature au mètre : l'écart reste sous 1,5 m.
            assertTrue(d < 1.5, "écart de $d m pour $text")
        }
    }

    @Test
    fun lectureDesFormatsCourants() {
        val a = Mgrs.parse("32U KV 92814 99399")
        val b = Mgrs.parse("32ukv9281499399")
        assertEquals(a, b)
        val km = Mgrs.parse("32UKV9299")
        assertEquals(92_000, km.easting)
        assertEquals(99_000, km.northing)
    }

    @Test
    fun exceptionNorvege() {
        // Bergen est en 32V malgré sa longitude (5,3° E), qui le placerait en 31.
        assertEquals(32, UtmProjection.zoneOf(LatLon(60.39, 5.32)))
    }
}
