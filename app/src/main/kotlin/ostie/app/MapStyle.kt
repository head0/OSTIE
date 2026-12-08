package ostie.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Builds the map style from the bundled template (`assets/map/style.json`).
 *
 * The template describes one map source, `base`. Each map on the phone gets its own copy of
 * those layers: the world map first, the region map on top, so the region hides the coarse
 * world wherever it has data and the world shows everywhere else (D-23). The relief file of the
 * region, when there is one, shades the ground under the water, the roads and the names (D-19).
 */
object MapStyle {
    fun compose(
        template: String,
        world: File?,
        region: File?,
        relief: File? = null,
        regionVector: Boolean = true,
        contours: File? = null,
        contoursLayers: String? = null,
    ): String {
        val style = JSONObject(template)
        val templateLayers = style.getJSONArray("layers")
        val templateSource = style.getJSONObject("sources").getJSONObject("base")

        val sources = JSONObject()
        val layers = JSONArray()
        // Layers without a source (the background) are drawn once, below everything.
        for (i in 0 until templateLayers.length()) {
            val layer = templateLayers.getJSONObject(i)
            if (!layer.has("source")) layers.put(layer)
        }
        for ((name, file) in listOfNotNull(world?.let { "world" to it }, region?.let { "region" to it })) {
            val url = "pmtiles://file://${file.absolutePath}"
            // A map made of images (an area cut out of a source, F-25) is drawn as it is: one layer.
            if (name == "region" && !regionVector) {
                sources.put(name, JSONObject().put("type", "raster").put("url", url).put("tileSize", 256))
                layers.put(JSONObject().put("id", "region-images").put("type", "raster").put("source", name))
                continue
            }
            sources.put(name, JSONObject(templateSource.toString()).put("url", url))
            for (i in 0 until templateLayers.length()) {
                val layer = templateLayers.getJSONObject(i)
                if (!layer.has("source")) continue
                if (relief != null && name == "region" && layer.getString("id") == SHADE_BELOW) {
                    sources.put(
                        "relief",
                        JSONObject()
                            .put("type", "raster-dem")
                            .put("url", "pmtiles://file://${relief.absolutePath}")
                            .put("encoding", "terrarium")
                            .put("tileSize", 256)
                            .put("attribution", "Terrain Tiles: SRTM, EU-DEM"),
                    )
                    layers.put(
                        JSONObject()
                            .put("id", "relief-hillshade")
                            .put("type", "hillshade")
                            .put("source", "relief")
                            .put(
                                "paint",
                                JSONObject()
                                    .put("hillshade-exaggeration", 0.35)
                                    .put("hillshade-shadow-color", "#473B24")
                                    .put("hillshade-highlight-color", "#FFFFFF"),
                            ),
                    )
                }
                if (contours != null &&
                    contoursLayers != null &&
                    name == "region" &&
                    layer.getString("id") == SHADE_BELOW
                ) {
                    sources.put(
                        "contours",
                        JSONObject().put("type", "vector").put("url", "pmtiles://file://${contours.absolutePath}"),
                    )
                    val lines = JSONObject(contoursLayers).getJSONArray("layers")
                    for (j in 0 until lines.length()) layers.put(lines.getJSONObject(j))
                }
                layers.put(
                    JSONObject(layer.toString())
                        .put("id", "$name-${layer.getString("id")}")
                        .put("source", name),
                )
            }
        }
        return style.put("sources", sources).put("layers", layers).toString()
    }

    // The template layer the hillshade and the contours go under: ground colours below it, water and all lines above.
    private const val SHADE_BELOW = "water"
}
