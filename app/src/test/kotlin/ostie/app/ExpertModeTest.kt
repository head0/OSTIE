package ostie.app

import ostie.core.map.CatalogueEntry
import ostie.core.map.InstalledMap
import ostie.core.map.SeeThrough
import ostie.core.map.TileSource
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExpertModeTest {
    private val region =
        CatalogueEntry("lux", "Luxembourg", "lux.pmtiles", "https://x/lux", 1, "00", listOf(5.0, 49.0, 7.0, 50.0), 14)
    private val source = TileSource("Aerial", "https://x/{z}/{x}/{y}.png")
    private val onPhone = OnPhone(InstalledMap("cut", "A cut area"), emptySet(), 1_000_000)

    private fun browsing() =
        ChooserState.Browsing(
            regions = listOf(region),
            installed = listOf(onPhone),
            sources = listOf(source),
            selected = 0,
        )

    @Test
    fun D72_myMapsShowsEveryWayToGetAMapToEveryone() {
        assertEquals(
            listOf(
                MapRow.Installed::class,
                MapRow.Region::class,
                MapRow.Source::class,
                MapRow.Import::class,
                MapRow.AddSource::class,
            ),
            browsing().rows.map { it::class },
        )
    }

    @Test
    fun D72_withNoMapAndNoCatalogueOnesOwnMapsAreStillThere() {
        val empty = ChooserState.Browsing(regions = null, installed = emptyList(), sources = emptyList(), selected = 0)
        assertEquals(listOf(MapRow.Import, MapRow.AddSource), empty.rows)
        assertEquals(MapRow.Import, empty.current)
    }

    @Test
    fun I4_aFreshInstallOpensMyMapsOnTheRegions() {
        val fresh =
            ChooserState.Browsing(
                regions = listOf(region),
                installed = emptyList(),
                sources = emptyList(),
                selected = 0,
            )
        assertEquals(MapRow.Region::class, fresh.current!!::class)
    }

    @Test
    fun D72_noExpertLineAnyMore() {
        assertTrue(menuActions().none { it.contains("expert") })
    }

    @Test
    fun D64_theLookOfEachMapGivesWayToTheViewOfAll() {
        // The saved look stays in the index but is no longer offered on the map's line.
        val image = OnPhone(InstalledMap("img", "Photo", seeThrough = SeeThrough.SIXTY), emptySet(), 1, vector = false)
        val row = browsing().copy(installed = listOf(image)).rows.first() as MapRow.Installed
        assertNull(row.look)
        assertEquals(SeeThrough.SIXTY, row.map.seeThrough)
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
