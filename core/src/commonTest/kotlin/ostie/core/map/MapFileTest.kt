package ostie.core.map

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MapFileTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun F01_recognisesPmtilesVersion3() {
        val header = "PMTiles".encodeToByteArray() + bytes(3) + ByteArray(100)
        assertTrue(MapFile.isPmtiles(header))
    }

    @Test
    fun F01_rejectsOtherFiles() {
        // A PDF, an older PMTiles version, a file too short to tell.
        assertFalse(MapFile.isPmtiles("%PDF-1.7".encodeToByteArray()))
        assertFalse(MapFile.isPmtiles("PMTiles".encodeToByteArray() + bytes(2)))
        assertFalse(MapFile.isPmtiles("PMT".encodeToByteArray()))
    }
}
