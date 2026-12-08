package ostie.app

import ostie.core.grid.GridLine
import ostie.core.grid.LatLon
import ostie.core.grid.Mgrs
import ostie.core.grid.ShortRef
import ostie.core.grid.UtmProjection
import java.nio.file.Files
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GridOverlayTest {
    private val southWest = LatLon(49.59, 6.10)
    private val northEast = LatLon(49.63, 6.16)

    private fun steps(lines: List<GridLine>) = lines.map { it.value % 10_000 == 0 }.toSet()

    @Test
    fun F15_wideViewHasTenKilometreLines() {
        val grid = gridFor(LatLon(49.3, 5.7), LatLon(49.9, 6.5), 40_000.0)
        assertTrue(grid.lines.isNotEmpty())
        assertEquals(setOf(true), steps(grid.lines))
        assertTrue(grid.subLines.isEmpty())
    }

    @Test
    fun F15_mediumViewHasKilometreSquares() {
        val grid = gridFor(southWest, northEast, 5_000.0)
        assertTrue(grid.lines.all { it.value % 1_000 == 0 })
        assertTrue(grid.lines.any { it.value % 10_000 != 0 })
        assertTrue(grid.subLines.isEmpty())
    }

    @Test
    fun F15_closeViewAlsoCutsEachSquareInNine() {
        val grid = gridFor(southWest, northEast, 2_000.0)
        assertTrue(grid.lines.all { it.value % 1_000 == 0 })
        assertTrue(grid.subLines.isNotEmpty())
        assertTrue(grid.subLines.all { it.value % 1_000 == 334 || it.value % 1_000 == 667 })
    }

    @Test
    fun F15_aVeryWideViewFallsBackThenGivesUp() {
        val country = gridFor(LatLon(46.0, 2.0), LatLon(52.0, 11.0), 600_000.0)
        assertTrue(country.lines.all { it.value % 100_000 == 0 })
        assertTrue(country.lines.isNotEmpty())
        assertTrue(gridFor(LatLon(30.0, -20.0), LatLon(70.0, 40.0), 4_000_000.0).lines.isEmpty())
    }

    @Test
    fun F15_noLineCrossesTheZoneLimit() {
        val metre = 1 / (111_320.0 * cos(Math.toRadians(49.6)))
        for (width in listOf(40_000.0, 5_000.0, 2_000.0)) {
            val grid = gridFor(LatLon(49.58, 5.97), LatLon(49.62, 6.03), width).let { it.lines + it.subLines }
            assertEquals(setOf(31, 32), grid.map { it.zone }.toSet(), "at $width m")
            for (line in grid) {
                val onItsSide = line.points.all { if (line.zone == 31) it.lon <= 6 + metre else it.lon >= 6 - metre }
                assertTrue(onItsSide, "$line")
            }
        }
    }

    @Test
    fun F15_squareNumbersAreThoseOfTheShortReference() {
        val here = LatLon(49.6116, 6.1319)
        val ref = ShortRef.of(Mgrs.from(here))
        val utm = UtmProjection.toUtm(here, 32)
        val lines = gridFor(southWest, northEast, 5_000.0).lines

        // The label of the line at the west (south) side of the square the point is in.
        fun labelBelow(
            kind: GridLine.Kind,
            coordinate: Double,
        ) = lines
            .filter { it.kind == kind && it.value <= coordinate }
            .maxBy { it.value }
            .label
            .toInt()

        assertEquals(ref.kmEasting, labelBelow(GridLine.Kind.EASTING, utm.easting))
        assertEquals(ref.kmNorthing, labelBelow(GridLine.Kind.NORTHING, utm.northing))
    }

    @Test
    fun D48_theHiddenGridIsStillHiddenAfterARestart() {
        val dir = Files.createTempDirectory("grid").toFile()
        try {
            assertTrue(GridSetting(dir).shown)
            GridSetting(dir).shown = false
            assertFalse(GridSetting(dir).shown)
            GridSetting(dir).shown = true
            assertTrue(GridSetting(dir).shown)
        } finally {
            dir.deleteRecursively()
        }
    }
}
