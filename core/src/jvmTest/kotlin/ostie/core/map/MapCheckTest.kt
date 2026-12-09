package ostie.core.map

import java.util.zip.GZIPInputStream
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * A2 (D-63, audit findings 1 and 2): a map file is checked before it is installed. The damaged
 * files of the audit are made here from a small real PMTiles file, the relief file of Kneiff
 * (see [ReliefFixtureTest]), the way the audit made them from a map.
 */
class MapCheckTest {
    private val good = checkNotNull(javaClass.getResourceAsStream("/kneiff.relief.pmtiles")).readBytes()

    private fun check(file: ByteArray): MapFault? =
        MapFile.check(
            file.size.toLong(),
            { offset, length -> file.copyOfRange(offset.toInt(), offset.toInt() + length) },
            { GZIPInputStream(it.inputStream()).use { s -> s.readBytes() } },
        )

    /** Writes a corner in degrees, as the header keeps it (degrees × 10⁷, little-endian). */
    private fun ByteArray.degrees(
        offset: Int,
        value: Int,
    ) = repeat(4) { this[offset + it] = (value ushr (8 * it)).toByte() }

    private fun ByteArray.degreesAt(offset: Int) =
        (0..3).fold(0) { sum, i ->
            sum or
                ((this[offset + i].toInt() and 0xFF) shl (8 * i))
        }

    /** The good file with the two numbers at `a` and `b` exchanged. */
    private fun swapped(
        a: Int,
        b: Int,
    ) = good.copyOf().apply {
        val first = degreesAt(a)
        degrees(a, degreesAt(b))
        degrees(b, first)
    }

    @Test
    fun A2_aRealMapIsAccepted() {
        assertNull(check(good))
    }

    @Test
    fun A2_northSouthOfSouthIsRefused() {
        assertEquals(MapFault.CORNERS, check(swapped(106, 114)))
    }

    @Test
    fun A2_eastWestOfWestIsRefused() {
        assertEquals(MapFault.CORNERS, check(swapped(102, 110)))
    }

    @Test
    fun A2_aRealHeaderFollowedByRandomBytesIsRefused() {
        // Same size as the real file, so every size the header gives still fits: only the table is wrong.
        val file = good.copyOf(MapFile.FULL_HEADER_BYTES) + Random(7).nextBytes(good.size - MapFile.FULL_HEADER_BYTES)
        assertEquals(MapFault.TABLE, check(file))
    }

    @Test
    fun A2_aMapCutRightAfterItsHeaderIsRefused() {
        assertEquals(MapFault.CUT, check(good.copyOf(MapFile.FULL_HEADER_BYTES)))
    }

    @Test
    fun A2_aMapCutToItsFirstThirdIsRefused() {
        // It shows what it has without crashing, but part of the area would be blank without a word:
        // an incomplete copy is refused, like a download that stopped (D-63, decided in block A2).
        assertEquals(MapFault.CUT, check(good.copyOf(good.size / 3)))
    }

    @Test
    fun A2_aMapWhoseTwoCornersAreTheSamePointIsAccepted() {
        // Not nonsense: a map of a single tile can be that small. It is drawn without a crash, and the
        // view centres on it (MapFile.frame).
        val file =
            good.copyOf().apply {
                degrees(110, degreesAt(102))
                degrees(114, degreesAt(106))
            }
        assertNull(check(file))
    }

    @Test
    fun A2_eightGoodBytesFollowedByRandomOnesAreRefused() {
        val file = good.copyOf(MapFile.HEADER_BYTES) + Random(11).nextBytes(300)
        assertNotNull(check(file))
    }

    @Test
    fun A2_aFileThatIsNotAMapIsSaidSo() {
        assertEquals(MapFault.NOT_PMTILES, check("%PDF-1.7 and so on".encodeToByteArray()))
        assertEquals(MapFault.NOT_PMTILES, check(ByteArray(0)))
    }

    @Test
    fun A2_aTableThatPointsOutsideTheTilesIsRefused() {
        // The tile part of the file announced 100 bytes long: the real table points further.
        val file = good.copyOf().apply { repeat(8) { this[64 + it] = if (it == 0) 100 else 0 } }
        assertEquals(MapFault.TABLE, check(file))
    }
}
