package ostie.core

import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LinePathTest {
    private val a = LatLon(49.6116004, 6.1319001)
    private val b = LatLon(-33.9248712, 18.4240553)
    private val c = LatLon(0.0000004, -0.0000004)

    @Test
    fun F02_aLineComesBackAsItWasWritten() {
        val back = LinePath.decode(mapOf(LinePath.field(0) to LinePath.encode(listOf(a, b, c))))
        assertEquals(3, back.size)
        for ((written, read) in listOf(a, b, c).zip(back)) {
            assertTrue(UtmProjection.distanceMeters(written, read) < 0.2, "$written became $read")
        }
    }

    @Test
    fun F02_chunksAreReadInTheOrderOfTheirNumber() {
        val fields =
            mapOf(
                LinePath.field(10) to LinePath.encode(listOf(c)),
                LinePath.field(2) to LinePath.encode(listOf(b)),
                LinePath.field(0) to LinePath.encode(listOf(a)),
                Fields.NAME to "Track 1",
            )
        val back = LinePath.decode(fields)
        assertEquals(listOf(49.6116, -33.924871, 0.0), back.map { it.lat })
    }

    @Test
    fun F02_aTrackGoesOnWithTheNextChunk() {
        assertEquals(0, LinePath.nextIndex(mapOf(Fields.NAME to "Track 1")))
        assertEquals(11, LinePath.nextIndex(mapOf("path.0" to "", "path.10" to "", "path.2" to "", "pathology" to "")))
    }

    @Test
    fun F02_whatCannotBeReadIsSkipped() {
        val fields = mapOf("path.0" to "49.5,6.1 nonsense 91,0 49.6,6.2", "path.x" to "1,1", "pathology" to "2,2")
        assertEquals(listOf(LatLon(49.5, 6.1), LatLon(49.6, 6.2)), LinePath.decode(fields))
    }
}
