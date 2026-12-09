package ostie.app

import ostie.core.map.CatalogueEntry
import ostie.core.map.InstalledMap
import ostie.core.map.SeeThrough
import ostie.core.map.TileSource
import ostie.core.module.BuiltinModules
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExpertModeTest {
    private val region =
        CatalogueEntry("lux", "Luxembourg", "lux.pmtiles", "https://x/lux", 1, "00", listOf(5.0, 49.0, 7.0, 50.0), 14)
    private val source = TileSource("Aerial", "https://x/{z}/{x}/{y}.png")
    private val onPhone = OnPhone(InstalledMap("cut", "A cut area"), emptySet(), 1_000_000)

    private fun browsing(expert: Boolean) =
        ChooserState.Browsing(
            regions = listOf(region),
            installed = listOf(onPhone),
            sources = listOf(source),
            selected = 0,
            expert = expert,
        )

    @Test
    fun D51_expertModeIsOffByDefault() {
        val dir = Files.createTempDirectory("expert").toFile()
        try {
            assertFalse(ExpertSetting(dir).on)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun D51_theChoiceIsKeptAfterARestart() {
        val dir = Files.createTempDirectory("expert").toFile()
        try {
            ExpertSetting(dir).on = true
            assertTrue(ExpertSetting(dir).on)
            ExpertSetting(dir).on = false
            assertFalse(ExpertSetting(dir).on)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun D51_off_theMapsScreenHasOnlyInstalledMapsAndRegions() {
        val rows = browsing(expert = false).rows
        assertEquals(listOf(MapRow.Installed::class, MapRow.Region::class), rows.map { it::class })
    }

    @Test
    fun D51_on_sourcesCuttingAndFilesAreThere() {
        val rows = browsing(expert = true).rows
        assertTrue(rows.any { it is MapRow.Source })
        assertTrue(rows.contains(MapRow.Import))
        assertTrue(rows.contains(MapRow.AddSource))
    }

    @Test
    fun D51_switchingOffLosesNothing() {
        val off = browsing(expert = false)
        assertEquals(listOf(source), off.sources)
        assertEquals(listOf(MapRow.Source(source)), off.copy(expert = true).rows.filterIsInstance<MapRow.Source>())
    }

    @Test
    fun D51_offWithNoMapAndNoCatalogueTheListIsEmptyAndHasNoCurrentLine() {
        val empty =
            ChooserState.Browsing(
                regions = null,
                installed = emptyList(),
                sources = listOf(source),
                selected = 0,
            )
        assertEquals(emptyList(), empty.rows)
        assertEquals(null, empty.current)
    }

    @Test
    fun D51_theMenuHasTheExpertLineAndItSaysTheState() {
        assertTrue(BuiltinModules.EXPERT_MODE in menuActions(expert = false))
        for (dir in listOf("values", "values-fr")) {
            val xml = File("src/main/res/$dir/strings.xml").readText()
            val on = Regex("""<string name="state_on">([^<]+)""").find(xml)?.groupValues?.get(1)
            val off = Regex("""<string name="state_off">([^<]+)""").find(xml)?.groupValues?.get(1)
            assertTrue(on != null && off != null, dir)
            assertNotEquals(on, off, dir)
        }
    }

    @Test
    fun D55_off_theLookSettingIsNotOnTheInstalledRows() {
        val row = browsing(expert = false).rows.first() as MapRow.Installed
        assertNull(row.look)
    }

    @Test
    fun D55_on_anImageMapShowsItsStepAndOnlyTheOwnStepIsAdjustable() {
        val image = OnPhone(InstalledMap("img", "Photo", seeThrough = SeeThrough.SIXTY), emptySet(), 1, vector = false)
        val state = browsing(expert = true).copy(installed = listOf(image), own = 40)
        val look = (state.rows.first() as MapRow.Installed).look!!
        assertEquals(SeeThrough.SIXTY, look.seeThrough)
        assertTrue(look.changed)
        assertFalse(look.adjustable)
        val own =
            (
                state
                    .copy(
                        installed = listOf(image.copy(map = image.map.copy(seeThrough = SeeThrough.OWN))),
                    ).rows
                    .first() as MapRow.Installed
            ).look!!
        assertTrue(own.adjustable)
        assertEquals(40, own.own)
    }

    @Test
    fun D55_on_aDrawnMapIsNeverAdjustableAndIsChangedOnlyAsLinesOnly() {
        val drawn = OnPhone(InstalledMap("d", "Drawn", linesOnly = true), emptySet(), 1)
        val look = (browsing(expert = true).copy(installed = listOf(drawn)).rows.first() as MapRow.Installed).look!!
        assertTrue(look.changed && !look.adjustable)
        assertFalse(LookSetting(vector = true, SeeThrough.THIRTY, linesOnly = false, own = 50).changed)
    }

    @Test
    fun D55_theOwnValueIsKeptAfterARestartAndStartsAtFiftyPercent() {
        val dir = Files.createTempDirectory("own").toFile()
        try {
            assertEquals(50, SeeThroughOwnSetting(dir).percent)
            SeeThroughOwnSetting(dir).percent = 30
            assertEquals(30, SeeThroughOwnSetting(dir).percent)
        } finally {
            dir.deleteRecursively()
        }
    }
}
