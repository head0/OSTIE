package ostie.app

import org.json.JSONObject
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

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
                region = region,
                relief = File("/maps/region-1.relief"),
                contours = File("/maps/region-1.contours"),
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
            layerIds(MapStyle.compose(template, null, region, contours = File("/c"), contoursLayers = contoursLayers))
        assertEquals("contours-labels", ids[ids.indexOf("region-water") - 1])
        assertFalse("relief-hillshade" in ids)
    }

    @Test
    fun D31_noContoursFileNoContours() {
        val style = MapStyle.compose(template, null, region, relief = File("/r"), contoursLayers = contoursLayers)
        assertFalse(layerIds(style).any { it.startsWith("contours") })
        assertFalse(JSONObject(style).getJSONObject("sources").has("contours"))
    }
}
