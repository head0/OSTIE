package ostie.core.grid

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Checks the MGRS code against the table of `tools/mgrs/make_reference.py`: points where the NGA
 * GEOTRANS engine and GeographicLib give the same 1 m reference. JVM only, because it reads a file.
 */
class MgrsReferenceTest {
    private class Row(
        val position: LatLon,
        val mgrs: String,
        val category: String,
    )

    private fun lines(name: String): List<List<String>> =
        (javaClass.getResourceAsStream("/mgrs/$name") ?: fail("mgrs/$name is missing"))
            .bufferedReader()
            .readLines()
            .drop(1)
            .map { it.split(',') }

    private val rows: List<Row> =
        lines("reference.csv").map { (lat, lon, mgrs, category) ->
            Row(LatLon(lat.toDouble(), lon.toDouble()), mgrs, category)
        }

    @Test
    fun F15_tableIsComplete() {
        assertTrue(rows.size > 6000, "only ${rows.size} rows")
    }

    @Test
    fun F15_toMgrsMatchesBothReferences() {
        val wrong =
            rows.mapNotNull { row ->
                val ours = runCatching { Mgrs.from(row.position).format().replace(" ", "") }.getOrElse { "$it" }
                if (ours == row.mgrs) null else "${row.category} ${row.position}: expected ${row.mgrs}, got $ours"
            }
        assertEquals(emptyList(), wrong.take(20), "${wrong.size} of ${rows.size} rows differ")
    }

    @Test
    fun F15_fromMgrsComesBackWithinTruncation() {
        val wrong =
            rows.mapNotNull { row ->
                // The reference names the south-west corner of the 1 m square holding the point.
                val d = UtmProjection.distanceMeters(row.position, Mgrs.parse(row.mgrs).toLatLon())
                if (d < 1.5) null else "${row.category} ${row.mgrs}: $d m from ${row.position}"
            }
        assertEquals(emptyList(), wrong.take(20), "${wrong.size} of ${rows.size} rows differ")
    }

    /**
     * Where the two references differ (see `tools/mgrs/README.md`), ours must still be one of the two
     * answers: GeographicLib's on a metre edge (plain truncation), GEOTRANS's at exactly 84° N
     * (still UTM band X; UPS is not handled).
     */
    @Test
    fun F15_whereReferencesDisagreeOursIsOneOfThem() {
        val disagreements = lines("disagreements.csv")
        assertTrue(disagreements.isNotEmpty())
        for ((lat, lon, geotrans, geographiclib) in disagreements) {
            val ours = Mgrs.from(LatLon(lat.toDouble(), lon.toDouble())).format().replace(" ", "")
            val expected = if (lat.toDouble() == 84.0) geotrans else geographiclib
            assertEquals(expected, ours, "at $lat, $lon")
        }
    }
}
