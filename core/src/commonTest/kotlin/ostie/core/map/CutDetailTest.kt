package ostie.core.map

import kotlin.test.Test
import kotlin.test.assertEquals

class CutDetailTest {
    @Test
    fun F25_eachZoomOfACutIsSaidInWordsFromWideToVeryFine() {
        val words = (0..19).map { CutDetail.of(it) }
        assertEquals(CutDetail.WIDE, words[0])
        assertEquals(CutDetail.WIDE, words[9])
        assertEquals(CutDetail.AREA, words[10])
        assertEquals(CutDetail.AREA, words[12])
        assertEquals(CutDetail.GROUND, words[13])
        assertEquals(CutDetail.GROUND, words[14])
        assertEquals(CutDetail.FINE, words[15])
        assertEquals(CutDetail.FINE, words[16])
        assertEquals(CutDetail.VERY_FINE, words[17])
        assertEquals(CutDetail.VERY_FINE, words[19])
        // Never coarser when the zoom goes up.
        assertEquals(words, words.sortedBy { it.ordinal })
    }

    @Test
    fun F25_metresPerPointAreRoundedToWhatTheEyeCanUse() {
        // At the equator, a 256-point tile at zoom 0 covers the whole Earth: 156,543 m per point.
        assertEquals(156543.0, CutDetail.metresPerPoint(0, 0.0))
        // Luxembourg, 49.6° north.
        assertEquals(25.0, CutDetail.metresPerPoint(12, 49.6))
        assertEquals(3.1, CutDetail.metresPerPoint(15, 49.6))
        assertEquals(0.8, CutDetail.metresPerPoint(17, 49.6))
        assertEquals(0.2, CutDetail.metresPerPoint(19, 49.6))
    }
}
