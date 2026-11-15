package ostie.core.search

import ostie.core.grid.LatLon
import ostie.core.grid.Mgrs
import ostie.core.grid.ShortRef
import ostie.core.grid.UtmProjection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SearchTest {
    private val luxembourgCity = LatLon(49.6116, 6.1319) // 32U KV 92814 99399
    private val view = LatLon(49.60, 6.12)

    private fun assertNear(
        expected: LatLon,
        actual: LatLon?,
        meters: Double = 5.0,
    ) {
        assertNotNull(actual)
        val d = UtmProjection.distanceMeters(expected, actual)
        assertTrue(d < meters, "expected $expected, found $actual ($d m away)")
    }

    @Test
    fun F21_fullMgrs() {
        for (text in listOf("32UKV9281499399", "32U KV 92814 99399", "32u kv 92814 99399")) {
            val hit = Search.find(text, view).single()
            assertEquals("32U KV 92814 99399", hit.title)
            assertNear(luxembourgCity, hit.position)
        }
    }

    @Test
    fun F21_shortReferenceNearTheView() {
        // Nearest first: the same reference also exists across the 6° E meridian, further away.
        val hit = Search.find("92 99-6", view).first()
        assertEquals("32U KV 92 99-6", hit.title)
        assertNear(luxembourgCity, hit.position, meters = 400.0)
    }

    @Test
    fun F21_ambiguousShortReferenceListsItsCandidates() {
        // On the 6° E meridian the same short reference exists in zones 31 and 32.
        val ref = ShortRef.of(Mgrs.from(LatLon(49.5, 6.0001)), withKey = false).format()
        val hits = Search.find(ref, LatLon(49.5, 6.0)).filter { it.title.endsWith(ref) }
        assertTrue(hits.size > 1, "expected several candidates, found $hits")
        assertTrue(hits.map { it.title.take(2) }.containsAll(listOf("31", "32")))
        assertEquals(hits.sortedBy { it.distanceMeters }, hits)
    }

    @Test
    fun F21_fourDigitsAreAlsoOfferedAsLatitudeLongitude() {
        val hits = Search.find("47 12", view)
        assertNear(LatLon(47.0, 12.0), hits.last().position)
    }

    @Test
    fun F21_decimalLatitudeLongitude() {
        val texts =
            listOf(
                "49.6116, 6.1319",
                "49.6116 6.1319",
                "49,6116 6,1319",
                "49,6116, 6,1319",
                "49,6116,6,1319",
                "49.6116N 6.1319E",
                "N 49.6116 E 6.1319",
                "6.1319E 49.6116N",
            )
        for (text in texts) assertNear(luxembourgCity, Search.readLatLon(text))
        assertNear(LatLon(-33.9, 18.4), Search.readLatLon("-33.9, 18.4"))
        assertNear(LatLon(48.4, -4.5), Search.readLatLon("48.4 N 4.5 O"))
    }

    @Test
    fun F21_degreesMinutesSeconds() {
        val texts =
            listOf(
                "49°36'41.8\"N 6°07'54.8\"E",
                "49° 36′ 41.8″ N, 6° 07′ 54.8″ E",
                "49 36 41.8 6 7 54.8",
                "N49°36.697' E6°07.914'",
                "49°36'41,8\"N 6°07'54,8\"E",
            )
        for (text in texts) assertNear(luxembourgCity, Search.readLatLon(text))
        assertNear(LatLon(-33.5, -70.25), Search.readLatLon("33°30'S 70°15'W"))
    }

    @Test
    fun F21_whatIsNotAPosition() {
        val texts = listOf("", "Point 1", "91, 0", "0, 181", "49 61 0 N 6 0 0 E", "49 N 6 N", "-49 N 6 E", "2026-11-14")
        for (text in texts) {
            assertNull(Search.readLatLon(text), "'$text' should not be read as a position")
        }
        assertTrue(Search.find("zzz", view).isEmpty())
    }

    @Test
    fun F21_ownPointsByName() {
        val places =
            listOf(
                Place("Bivouac", LatLon(49.7, 6.2)),
                Place("Point 1", LatLon(49.9, 6.1)),
                Place("Point 2", view),
            )
        assertEquals(listOf("Point 2", "Point 1"), Search.find("poi", view, places).map { it.title })
        // Nothing typed: every point, nearest first.
        assertEquals(listOf("Point 2", "Bivouac", "Point 1"), Search.find(" ", view, places).map { it.title })
    }
}
