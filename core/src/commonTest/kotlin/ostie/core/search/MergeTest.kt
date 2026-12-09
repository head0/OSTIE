package ostie.core.search

import ostie.core.grid.LatLon
import kotlin.test.Test
import kotlin.test.assertEquals

/** D-53: the search reads the names of every installed map. */
class MergeTest {
    private fun hit(
        title: String,
        lat: Double,
        lon: Double,
        rank: Int = 0,
    ) = Hit(title, LatLon(lat, lon), distanceMeters = 0.0, rank = rank)

    @Test
    fun D53_aPlaceOfEachMapIsFound() {
        val upper = listOf(hit("Metz", 49.12, 6.17))
        val lower = listOf(hit("Esch-sur-Alzette", 49.50, 5.98))
        assertEquals(listOf("Metz", "Esch-sur-Alzette"), Search.merge(listOf(upper, lower), 10).map { it.title })
    }

    @Test
    fun D53_aPlaceInTwoMapsIsListedOnce_andTheUpperMapsPositionKept() {
        val upper = listOf(hit("Thionville", 49.3580, 6.1680))
        // The same town in the other map: the name is the same and the point a few dozen metres away.
        val lower = listOf(hit("thionville", 49.3583, 6.1685), hit("Thionville", 49.30, 6.30))
        val merged = Search.merge(listOf(upper, lower), 10)
        assertEquals(2, merged.size, "the namesake 10 km away is another place")
        assertEquals(LatLon(49.3580, 6.1680), merged.first { it.position.lat > 49.35 }.position)
    }

    @Test
    fun D53_placesStayBeforeStreetsAndTheLimitHolds() {
        val upper = listOf(hit("Rue A", 49.0, 6.0, rank = 5), hit("Ville A", 49.1, 6.1, rank = 1))
        val lower = listOf(hit("Ville B", 49.2, 6.2, rank = 1), hit("Rue B", 49.3, 6.3, rank = 5))
        assertEquals(listOf("Ville A", "Ville B", "Rue A"), Search.merge(listOf(upper, lower), 3).map { it.title })
    }
}
