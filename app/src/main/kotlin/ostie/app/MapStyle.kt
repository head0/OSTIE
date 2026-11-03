package ostie.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Builds the map style from the bundled template (`assets/map/style.json`).
 *
 * The template describes one map source, `base`. Each map on the phone gets its own copy of
 * those layers: the world map first, the region map on top, so the region hides the coarse
 * world wherever it has data and the world shows everywhere else (D-23).
 */
object MapStyle {
    fun compose(
        template: String,
        world: File?,
        region: File?,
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
            sources.put(name, JSONObject(templateSource.toString()).put("url", "pmtiles://file://${file.absolutePath}"))
            for (i in 0 until templateLayers.length()) {
                val layer = templateLayers.getJSONObject(i)
                if (!layer.has("source")) continue
                layers.put(
                    JSONObject(layer.toString())
                        .put("id", "$name-${layer.getString("id")}")
                        .put("source", name),
                )
            }
        }
        return style.put("sources", sources).put("layers", layers).toString()
    }
}
