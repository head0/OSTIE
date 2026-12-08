package ostie.core.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MapCatalogueTest {
    private fun entry(id: String) =
        """{"id":"$id","name":"Name of $id","file":"$id.pmtiles","url":"https://example.org/$id.pmtiles",""" +
            """"bytes":71000000,"sha256":"ab12","bbox":[5.85,49.0,6.55,49.7],"maxzoom":15}"""

    private fun catalogue(vararg ids: String) =
        """{"format":"ostie-map-catalogue","version":"1","build":"20261103","attribution":"© OpenStreetMap",""" +
            """"regions":[${ids.joinToString(",") { entry(it) }}],"world":${entry("world")},"later":"ignored"}"""

    @Test
    fun F01_readsTheCatalogue() {
        val c = MapCatalogue.parse(catalogue("metz-luxembourg", "provence"))
        assertEquals("20261103", c.build)
        assertEquals(listOf("metz-luxembourg", "provence"), c.regions.map { it.id })
        assertEquals(71_000_000L, c.regions[0].bytes)
        assertEquals(listOf(5.85, 49.0, 6.55, 49.7), c.regions[0].bbox)
        assertEquals("world.pmtiles", c.world?.file)
    }

    @Test
    fun F21_readsTheNamesFileOfARegion() {
        val names = CatalogueFile("a.names", "https://example.org/a.names", 4_000_000L, "cd34")
        val json =
            ""","names":{"file":"a.names","url":"https://example.org/a.names","bytes":4000000,"sha256":"cd34"}}"""
        val c = MapCatalogue.parse(catalogue("a", "b").replaceFirst(""""maxzoom":15}""", """"maxzoom":15""" + json))
        assertEquals(names, c.regions[0].names)
        assertEquals(null, c.regions[1].names)
    }

    @Test
    fun D31_readsTheContoursFileOfARegion() {
        val contours =
            CatalogueFile("a.contours.pmtiles", "https://example.org/a.contours.pmtiles", 17_000_000L, "ef56")
        val json =
            ""","contours":{"file":"a.contours.pmtiles","url":"https://example.org/a.contours.pmtiles",""" +
                """"bytes":17000000,"sha256":"ef56"}}"""
        val c = MapCatalogue.parse(catalogue("a", "b").replaceFirst(""""maxzoom":15}""", """"maxzoom":15""" + json))
        assertEquals(contours, c.regions[0].contours)
        assertEquals(null, c.regions[1].contours)
        val bad =
            catalogue("a").replaceFirst(
                """"maxzoom":15}""",
                """"maxzoom":15""" + json.replace("\"file\":\"a.", "\"file\":\"../a."),
            )
        assertEquals(
            null,
            MapCatalogue
                .parse(bad)
                .regions
                .single()
                .contours,
        )
    }

    @Test
    fun F01_theSizeShownCountsEveryFileDownloadedWithTheMap() {
        val file = {
            name: String,
            bytes: Long,
            ->
            """"$name":{"file":"a.$name","url":"u","bytes":$bytes,"sha256":"s"}"""
        }
        val extras = listOf(file("names", 4_000_000), file("relief", 30_000_000), file("contours", 17_000_000))
        val c =
            MapCatalogue.parse(
                catalogue("a", "b").replaceFirst(""""maxzoom":15}""", """"maxzoom":15,${extras.joinToString(",")}}"""),
            )
        assertEquals(122_000_000L, c.regions[0].downloadBytes)
        assertEquals(71_000_000L, c.regions[1].downloadBytes)
    }

    @Test
    fun D24_fileNamesThatLeaveTheirFolderAreRefused() {
        assertTrue(MapCatalogue.isPlainFileName("provence.relief.pmtiles"))
        val refused = listOf("", " ", "../maps/region.pmtiles", "a/b.pmtiles", "a\\b.pmtiles", "..", ".hidden", "a\nb")
        for (name in refused) assertFalse(MapCatalogue.isPlainFileName(name), name)
        val bad = catalogue("a", "b").replaceFirst("\"file\":\"a.pmtiles\"", "\"file\":\"../a.pmtiles\"")
        assertEquals(listOf("b"), MapCatalogue.parse(bad).regions.map { it.id })
        val badNames =
            catalogue("a").replaceFirst(
                "\"maxzoom\":15}",
                """"maxzoom":15,"names":{"file":"../x.names","url":"u","bytes":1,"sha256":"s"}}""",
            )
        val region = MapCatalogue.parse(badNames).regions.single()
        assertEquals(null, region.names)
    }

    @Test
    fun F01_offersLuxembourgFirstWhenAvailable() {
        assertEquals(1, MapCatalogue.parse(catalogue("provence", "luxembourg")).defaultIndex())
        assertEquals(0, MapCatalogue.parse(catalogue("provence", "normandie")).defaultIndex())
    }

    @Test
    fun F01_rejectsOtherFiles() {
        assertFailsWith<IllegalArgumentException> { MapCatalogue.parse("""{"format":"other"}""") }
        assertFailsWith<IllegalArgumentException> {
            MapCatalogue.parse(catalogue("luxembourg").replace("\"version\":\"1\"", "\"version\":\"9\""))
        }
    }
}
