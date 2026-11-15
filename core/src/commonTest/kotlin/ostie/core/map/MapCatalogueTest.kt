package ostie.core.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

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
