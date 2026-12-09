package ostie.app

import ostie.core.grid.LatLon
import ostie.core.map.MapFault
import ostie.core.map.PmtilesWriter
import ostie.core.map.Relief
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPOutputStream
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * A2 (D-63): the check a map file goes through before [MapFiles] installs it, on real files in a
 * folder, with the phone's own way of reading them and of unpacking the table. The cases themselves
 * are in `core` (`MapCheckTest`).
 */
class MapFilesCheckTest {
    private val dir: File = Files.createTempDirectory("maps").toFile()

    @AfterTest
    fun clean() {
        dir.deleteRecursively()
    }

    /** A map of one tile of ten bytes, laid out as OSTIE writes the maps it cuts. */
    private fun map(
        southWest: LatLon,
        northEast: LatLon,
    ): ByteArray {
        val packed = ByteArrayOutputStream()
        GZIPOutputStream(packed).use { it.write(PmtilesWriter.directory(listOf(Relief.Entry(0, 0, 10, 1)))) }
        val root = packed.toByteArray()
        val layout = PmtilesWriter.Layout(root.size, 0, 0, 10, 1, PmtilesWriter.TILES_PNG, 0, 0, southWest, northEast)
        return PmtilesWriter.header(layout) + root + ByteArray(10)
    }

    private fun fault(bytes: ByteArray): MapFault? = MapFiles.fault(File(dir, "a.pmtiles").apply { writeBytes(bytes) })

    private val good = map(LatLon(49.0, 5.0), LatLon(50.0, 6.0))

    @Test
    fun A2_aGoodFileIsAccepted() {
        assertNull(fault(good))
    }

    @Test
    fun A2_swappedCornersAreRefused() {
        assertEquals(MapFault.CORNERS, fault(map(LatLon(50.0, 5.0), LatLon(49.0, 6.0))))
    }

    @Test
    fun A2_aFileCutAfterItsHeaderIsRefused() {
        assertEquals(MapFault.CUT, fault(good.copyOf(127)))
    }

    @Test
    fun A2_aTableThatCannotBeUnpackedIsRefused() {
        val file = good.copyOf().apply { fill(0x55, 127, size - 10) }
        assertEquals(MapFault.TABLE, fault(file))
    }
}
