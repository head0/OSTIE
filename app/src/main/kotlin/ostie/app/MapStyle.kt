package ostie.app

import org.json.JSONArray
import org.json.JSONObject
import ostie.core.grid.LatLon
import java.io.File

/** One installed map as the style draws it (D-53). The rectangle and `minZoom` come from the map's header. */
class StyleMap(
    val file: File,
    val vector: Boolean = true,
    val relief: File? = null,
    val contours: File? = null,
    val southWest: LatLon? = null,
    val northEast: LatLon? = null,
    val minZoom: Int = 0,
)

/**
 * Builds the map style from the bundled template (`assets/map/style.json`).
 *
 * The template describes one map source, `base`. Each map on the phone gets its own copy of
 * those layers: the world map first, then the installed maps from the lowest to the upper one (D-23,
 * D-53). The first installed map hides the coarse world wherever it has data, as its earth layer is
 * opaque. Every map above it first gets a rectangle of the ground colour over its whole area, so
 * that nothing of the maps below shows through it, empty corners included. The relief file of a
 * map, when there is one, shades the ground under the water, the roads and the names (D-19); its
 * contours go with it (D-31).
 */
object MapStyle {
    fun compose(
        template: String,
        world: File?,
        maps: List<StyleMap>,
        contoursLayers: String? = null,
    ): String {
        val style = JSONObject(template)
        val templateLayers = style.getJSONArray("layers")
        val templateSource = style.getJSONObject("sources").getJSONObject("base")

        val sources = JSONObject()
        val layers = JSONArray()
        var ground = "#FBFAF6"
        // Layers without a source (the background) are drawn once, below everything.
        for (i in 0 until templateLayers.length()) {
            val layer = templateLayers.getJSONObject(i)
            if (layer.has("source")) continue
            layers.put(layer)
            layer
                .optJSONObject("paint")
                ?.optString("background-color")
                ?.takeIf { it.isNotEmpty() }
                ?.let { ground = it }
        }

        fun url(file: File) = "pmtiles://file://${file.absolutePath}"
        world?.let { addLayers("world", "", it, templateLayers, templateSource, sources, layers) }
        for ((index, map) in maps.withIndex()) {
            // The first map keeps the names of the single-map style; the others get a number.
            val suffix = if (index == 0) "" else "${index + 1}"
            val name = "region$suffix"
            val sw = map.southWest
            val ne = map.northEast
            if (index > 0 && sw != null && ne != null) {
                sources.put("$name-area", cover(sw, ne))
                layers.put(
                    JSONObject()
                        .put("id", "$name-cover")
                        .put("type", "fill")
                        .put("source", "$name-area")
                        .put("minzoom", map.minZoom)
                        .put("paint", JSONObject().put("fill-color", ground).put("fill-antialias", false)),
                )
            }
            // A map made of images (an area cut out of a source, F-25) is drawn as it is: one layer.
            if (!map.vector) {
                sources.put(name, JSONObject().put("type", "raster").put("url", url(map.file)).put("tileSize", 256))
                layers.put(JSONObject().put("id", "$name-images").put("type", "raster").put("source", name))
                continue
            }
            addLayers(name, suffix, map.file, templateLayers, templateSource, sources, layers) { layer ->
                if (layer.getString("id") != SHADE_BELOW) return@addLayers
                if (map.relief != null) {
                    sources.put(
                        "relief$suffix",
                        JSONObject()
                            .put("type", "raster-dem")
                            .put("url", url(map.relief))
                            .put("encoding", "terrarium")
                            .put("tileSize", 256)
                            .put("attribution", "Terrain Tiles: SRTM, EU-DEM"),
                    )
                    layers.put(
                        JSONObject()
                            .put("id", "relief-hillshade$suffix")
                            .put("type", "hillshade")
                            .put("source", "relief$suffix")
                            .put(
                                "paint",
                                JSONObject()
                                    .put("hillshade-exaggeration", 0.6)
                                    .put("hillshade-shadow-color", "#473B24")
                                    .put("hillshade-highlight-color", "#FFFFFF"),
                            ),
                    )
                }
                if (map.contours != null && contoursLayers != null) {
                    sources.put(
                        "contours$suffix",
                        JSONObject().put("type", "vector").put("url", url(map.contours)),
                    )
                    val lines = JSONObject(contoursLayers).getJSONArray("layers")
                    for (j in 0 until lines.length()) {
                        val line = lines.getJSONObject(j)
                        layers.put(
                            JSONObject(line.toString())
                                .put("id", line.getString("id") + suffix)
                                .put("source", "contours$suffix"),
                        )
                    }
                }
            }
        }
        return style.put("sources", sources).put("layers", layers).toString()
    }

    /** The template's layers over one map file, each with the map's name in its id. `before` runs ahead of each. */
    private fun addLayers(
        name: String,
        suffix: String,
        file: File,
        templateLayers: JSONArray,
        templateSource: JSONObject,
        sources: JSONObject,
        layers: JSONArray,
        before: (JSONObject) -> Unit = {},
    ) {
        sources.put(name, JSONObject(templateSource.toString()).put("url", "pmtiles://file://${file.absolutePath}"))
        for (i in 0 until templateLayers.length()) {
            val layer = templateLayers.getJSONObject(i)
            if (!layer.has("source")) continue
            before(layer)
            layers.put(JSONObject(layer.toString()).put("id", "$name-${layer.getString("id")}").put("source", name))
        }
    }

    private fun cover(
        sw: LatLon,
        ne: LatLon,
    ): JSONObject {
        fun point(
            lon: Double,
            lat: Double,
        ) = JSONArray().put(lon).put(lat)
        val ring =
            JSONArray()
                .put(point(sw.lon, sw.lat))
                .put(point(ne.lon, sw.lat))
                .put(point(ne.lon, ne.lat))
                .put(point(sw.lon, ne.lat))
                .put(point(sw.lon, sw.lat))
        val polygon = JSONObject().put("type", "Polygon").put("coordinates", JSONArray().put(ring))
        return JSONObject()
            .put("type", "geojson")
            .put("data", JSONObject().put("type", "Feature").put("properties", JSONObject()).put("geometry", polygon))
    }

    // The template layer the hillshade and the contours go under: ground colours below it, water and all lines above.
    private const val SHADE_BELOW = "water"
}
