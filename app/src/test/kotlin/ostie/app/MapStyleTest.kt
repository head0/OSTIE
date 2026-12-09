package ostie.app

import org.json.JSONObject
import ostie.core.grid.LatLon
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MapStyleTest {
    private val template = File("src/main/assets/map/style.json").readText()
    private val contoursLayers = File("src/main/assets/map/contours-layers.json").readText()
    private val region = File("/maps/region-1.pmtiles")

    private fun layerIds(style: String): List<String> {
        val layers = JSONObject(style).getJSONArray("layers")
        return (0 until layers.length()).map { layers.getJSONObject(it).getString("id") }
    }

    @Test
    fun D31_contoursGoAboveTheHillshadeAndUnderTheWater() {
        val style =
            MapStyle.compose(
                template,
                world = null,
                maps =
                    listOf(
                        StyleMap(
                            region,
                            relief = File("/maps/region-1.relief"),
                            contours = File("/maps/region-1.contours"),
                        ),
                    ),
                contoursLayers = contoursLayers,
            )
        val ids = layerIds(style)
        val water = ids.indexOf("region-water")
        assertEquals(
            listOf("relief-hillshade", "contours", "contours-index", "contours-labels", "region-water"),
            ids.subList(water - 4, water + 1),
        )
        val source = JSONObject(style).getJSONObject("sources").getJSONObject("contours")
        assertEquals("vector", source.getString("type"))
        assertEquals("pmtiles://file://${File("/maps/region-1.contours").absolutePath}", source.getString("url"))
    }

    @Test
    fun D31_contoursWithoutRelief() {
        val ids =
            layerIds(MapStyle.compose(template, null, listOf(StyleMap(region, contours = File("/c"))), contoursLayers))
        assertEquals("contours-labels", ids[ids.indexOf("region-water") - 1])
        assertFalse("relief-hillshade" in ids)
    }

    @Test
    fun D31_noContoursFileNoContours() {
        val style = MapStyle.compose(template, null, listOf(StyleMap(region, relief = File("/r"))), contoursLayers)
        assertFalse(layerIds(style).any { it.startsWith("contours") })
        assertFalse(JSONObject(style).getJSONObject("sources").has("contours"))
    }

    private val lower =
        StyleMap(File("/maps/a.pmtiles"), relief = File("/maps/a.relief"), contours = File("/maps/a.contours"))
    private val upper =
        StyleMap(
            File("/maps/b.pmtiles"),
            contours = File("/maps/b.contours"),
            southWest = LatLon(49.0, 5.5),
            northEast = LatLon(50.0, 6.5),
            minZoom = 4,
        )

    @Test
    fun D53_twoMaps_theUpperOnesGroundHidesTheLowerOneBetweenTheTwo() {
        val ids = layerIds(MapStyle.compose(template, File("/world.pmtiles"), listOf(lower, upper), contoursLayers))
        val firstOfUpper = ids.indexOf("region2-cover")
        // The lower map's layers (its last one is the place names), then the ground rectangle, then the upper map's.
        assertEquals("region-places-country", ids[firstOfUpper - 1])
        assertEquals("region2-earth", ids[firstOfUpper + 1])
        assertTrue(ids.indexOf("region-water") < firstOfUpper)
        assertTrue(ids.indexOf("region2-water") > firstOfUpper)
        // The world is under both, and the single background comes first.
        assertTrue(ids.indexOf("world-water") < ids.indexOf("region-earth"))
        assertEquals(1, ids.count { it == "background" })
    }

    @Test
    fun D53_theGroundRectangleIsTheMapsRectangleInTheStylesGroundColour() {
        val style = JSONObject(MapStyle.compose(template, null, listOf(lower, upper), contoursLayers))
        val ring =
            style
                .getJSONObject("sources")
                .getJSONObject("region2-area")
                .getJSONObject("data")
                .getJSONObject("geometry")
                .getJSONArray("coordinates")
                .getJSONArray(0)
        assertEquals("[5.5,49]", ring.getJSONArray(0).toString())
        assertEquals("[6.5,50]", ring.getJSONArray(2).toString())
        val layers = style.getJSONArray("layers")
        val cover = (0 until layers.length()).map(layers::getJSONObject).first { it.getString("id") == "region2-cover" }
        assertEquals("#FBFAF6", cover.getJSONObject("paint").getString("fill-color"))
        // Below its first zoom a map draws nothing, so it must not hide the world either.
        assertEquals(4, cover.getInt("minzoom"))
    }

    @Test
    fun D53_reliefAndContoursExistOnlyForAMapThatHasTheFile() {
        val style = JSONObject(MapStyle.compose(template, null, listOf(lower, upper), contoursLayers))
        val sources = style.getJSONObject("sources")
        assertTrue(sources.has("relief") && sources.has("contours") && sources.has("contours2"))
        assertFalse(sources.has("relief2"))
        val ids = layerIds(style.toString())
        assertTrue("relief-hillshade" in ids && "contours-index2" in ids)
        assertFalse("relief-hillshade2" in ids)
        assertEquals(
            "contours2",
            style.getJSONArray("layers").let { l ->
                (0 until l.length())
                    .map(
                        l::getJSONObject,
                    ).first { it.getString("id") == "contours-index2" }
                    .getString("source")
            },
        )
    }

    @Test
    fun D53_aSingleMapIsDrawnExactlyAsBefore() {
        val ids = layerIds(MapStyle.compose(template, File("/w.pmtiles"), listOf(StyleMap(region)), contoursLayers))
        assertFalse(ids.any { it.contains("cover") })
        assertTrue(ids.all { it == "background" || it.startsWith("world-") || it.startsWith("region-") })
    }

    @Test
    fun D53_aMapOfImagesAboveIsStillOneLayerAboveItsGround() {
        val images =
            StyleMap(
                File("/maps/c.pmtiles"),
                vector = false,
                southWest = LatLon(49.0, 5.5),
                northEast = LatLon(50.0, 6.5),
            )
        val ids = layerIds(MapStyle.compose(template, null, listOf(lower, images), contoursLayers))
        assertEquals(listOf("region2-cover", "region2-images"), ids.takeLast(2))
    }
}
