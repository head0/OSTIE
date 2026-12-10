package ostie.app

import org.json.JSONArray
import org.json.JSONObject
import ostie.core.grid.LatLon
import ostie.core.map.MapLook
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
    /** How it is drawn over the map below (D-55): the see-through of an image map, lines only for a drawn one. */
    val look: MapLook = MapLook(),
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
 *
 * D-55: an image map can be see-through (`look.opacity`), and then has no ground rectangle under
 * it; a drawn map can be lines only (`look.linesOnly`): no ground colours, no hillshade and no
 * rectangle, so the map below shows through between its lines.
 */
object MapStyle {
    fun compose(
        template: String,
        world: File?,
        maps: List<StyleMap>,
        contoursLayers: String? = null,
        /** The Map panel's *Relief* and *Contour lines* (block I3). */
        relief: Boolean = true,
        contours: Boolean = true,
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
            val seeThrough = !map.vector && map.look.opacity < 1.0
            val linesOnly = map.vector && map.look.linesOnly
            if (index > 0 && sw != null && ne != null && !seeThrough && !linesOnly) {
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
                val images = JSONObject().put("id", "$name-images").put("type", "raster").put("source", name)
                if (seeThrough) images.put("paint", JSONObject().put("raster-opacity", map.look.opacity))
                layers.put(images)
                continue
            }
            addLayers(name, suffix, map.file, templateLayers, templateSource, sources, layers, linesOnly) { layer ->
                if (layer.getString("id") != SHADE_BELOW) return@addLayers
                // A photo has its own shadows: lines only drops the hillshade too.
                if (relief && map.relief != null && !linesOnly) {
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
                if (contours && map.contours != null && contoursLayers != null) {
                    sources.put(
                        "contours$suffix",
                        JSONObject().put("type", "vector").put("url", url(map.contours)),
                    )
                    val lines = JSONObject(contoursLayers).getJSONArray("layers")
                    for (j in 0 until lines.length()) {
                        val line = lines.getJSONObject(j)
                        if (linesOnly && line.getString("type") == "line") {
                            layers.put(contoursHalo(line, "contours$suffix", suffix))
                        }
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
        linesOnly: Boolean = false,
        before: (JSONObject) -> Unit = {},
    ) {
        sources.put(name, JSONObject(templateSource.toString()).put("url", "pmtiles://file://${file.absolutePath}"))
        for (i in 0 until templateLayers.length()) {
            val layer = templateLayers.getJSONObject(i)
            if (!layer.has("source")) continue
            before(layer)
            val id = layer.getString("id")
            if (linesOnly && id in GROUND_LAYERS) continue
            val copy = JSONObject(layer.toString()).put("id", "$name-$id").put("source", name)
            // A lake keeps its edge, as a line, when its colour is gone.
            if (linesOnly && id == WATER_AREA) {
                copy.put("type", "line").put("paint", JSONObject().put("line-color", WATER_EDGE).put("line-width", 1.2))
            }
            if (linesOnly && id == PATHS_HALO) copy.put("paint", softHalo())
            layers.put(copy)
        }
    }

    /** A pale line under a contour, so that it reads over a dark forest as well as over bare ground (D-55). */
    private fun contoursHalo(
        line: JSONObject,
        source: String,
        suffix: String,
    ): JSONObject =
        JSONObject(line.toString())
            .put("id", line.getString("id") + "-halo" + suffix)
            .put("source", source)
            .put("paint", softHalo())

    /** The pale edge under a line in lines only: thin, faint and blurred, so a photo still shows around it (D-62). */
    private fun softHalo() =
        JSONObject()
            .put("line-color", "#FFFFFF")
            .put("line-opacity", 0.4)
            .put("line-blur", 1)
            .put("line-width", JSONArray("[\"interpolate\",[\"linear\"],[\"zoom\"],10,1.4,13,2,16,3]"))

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

    // What lines only drops (D-55): the ground colours. Water keeps its edge; buildings, roads, paths and names stay.
    private val GROUND_LAYERS = setOf("earth", "forest", "landuse")
    private const val WATER_AREA = "water"
    private const val PATHS_HALO = "paths-halo"
    private const val WATER_EDGE = "#2F7FBF"
}
