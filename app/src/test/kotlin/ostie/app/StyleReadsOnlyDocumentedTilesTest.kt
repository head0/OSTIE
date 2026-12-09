package ostie.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * D-52: the look of the map can change without any map being rebuilt, as long as the style reads only what
 * `docs/formats/map-tiles.json` (the list behind `map-tiles.md`) promises: same tile layers, same attributes,
 * same values.
 */
class StyleReadsOnlyDocumentedTilesTest {
    private val style = JSONObject(File("src/main/assets/map/style.json").readText())
    private val tiles = JSONObject(File("../docs/formats/map-tiles.json").readText()).getJSONObject("layers")

    private fun strings(a: JSONArray): List<String> = (0 until a.length()).mapNotNull { a.opt(it) as? String }

    /** Every attribute and value a filter or a property expression reads, as (attribute, value or null). */
    private fun reads(
        e: Any?,
        out: MutableList<Pair<String, String?>>,
    ) {
        if (e !is JSONArray) return
        val op = e.optString(0)
        val attr = (e.opt(1) as? JSONArray)?.takeIf { it.optString(0) == "get" }?.optString(1)
        when {
            (op == "get" || op == "has") && e.opt(1) is String -> out += e.getString(1) to null
            op == "==" && attr != null -> out += attr to e.optString(2)
            op == "in" && attr != null -> {
                val set = (e.opt(2) as? JSONArray)?.takeIf { it.optString(0) == "literal" }?.optJSONArray(1)
                strings(set ?: JSONArray()).forEach { out += attr to it }
            }
        }
        for (i in 0 until e.length()) reads(e.opt(i), out)
    }

    /** What the style reads that `map-tiles.json` does not list. */
    private fun undocumented(style: JSONObject): List<String> {
        val problems = mutableListOf<String>()
        val layers = style.getJSONArray("layers")
        for (i in 0 until layers.length()) {
            val layer = layers.getJSONObject(i)
            if (!layer.has("source-layer")) continue
            val id = layer.getString("id")
            val name = layer.getString("source-layer")
            if (!tiles.has(name)) {
                problems += "$id reads the tile layer '$name'"
                continue
            }
            val allowed = tiles.getJSONObject(name).getJSONObject("attributes")
            val found = mutableListOf<Pair<String, String?>>()
            for (key in listOf("filter", "layout", "paint")) reads(layer.opt(key), found)
            for ((attr, value) in found) {
                if (!allowed.has(attr)) {
                    problems += "$id reads '$name.$attr'"
                    continue
                }
                val values = strings(allowed.getJSONArray(attr))
                // An empty list means any value (names, ranks).
                if (value != null &&
                    values.isNotEmpty() &&
                    value !in values
                ) {
                    problems += "$id reads '$name.$attr' = '$value'"
                }
            }
        }
        return problems
    }

    @Test
    fun D52_everyLayerAttributeAndValueTheStyleReadsIsDocumented() {
        assertEquals(emptyList(), undocumented(style))
    }

    @Test
    fun D52_aStyleThatReadsSomethingNewIsCaught() {
        val text = style.toString()
        for (bad in listOf(
            "\"source-layer\":\"roads\"" to "\"source-layer\":\"pois\"",
            "\"path\"" to "\"track\"",
            "\"name\"" to "\"name:fr\"",
        )) {
            assertTrue(
                undocumented(JSONObject(text.replace(bad.first, bad.second))).isNotEmpty(),
                "not caught: ${bad.second}",
            )
        }
    }
}
