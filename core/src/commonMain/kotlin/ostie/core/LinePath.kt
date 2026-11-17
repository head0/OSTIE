package ostie.core

import ostie.core.grid.LatLon
import kotlin.math.roundToLong

/**
 * The points of a line object (a track, later a drawn line), kept in its fields as chunks
 * `path.0`, `path.1`… A line grows by adding a chunk, never by rewriting one, so recording a
 * track costs one small event now and then. Format: `docs/formats/session-file.md`.
 */
object LinePath {
    const val PREFIX = "path."

    fun field(index: Int): String = "$PREFIX$index"

    /** The number the next chunk of a line takes: one more than the highest already there. */
    fun nextIndex(fields: Map<String, String>): Int =
        fields.keys
            .mapNotNull { key -> key.removePrefix(PREFIX).toIntOrNull()?.takeIf { key.startsWith(PREFIX) } }
            .maxOrNull()
            ?.plus(1) ?: 0

    /** "49.6116,6.1319 49.6117,6.132": latitude, longitude, to a millionth of a degree. */
    fun encode(points: List<LatLon>): String = points.joinToString(" ") { "${micro(it.lat)},${micro(it.lon)}" }

    /** Every point of the line, chunks in the order of their number. What cannot be read is skipped. */
    fun decode(fields: Map<String, String>): List<LatLon> =
        fields
            .mapNotNull { (key, value) ->
                val index = key.removePrefix(PREFIX).toIntOrNull()?.takeIf { key.startsWith(PREFIX) }
                index?.let { it to value }
            }.sortedBy { it.first }
            .flatMap { (_, chunk) -> chunk.split(' ') }
            .mapNotNull { pair ->
                val lat = pair.substringBefore(',').toDoubleOrNull()
                val lon = pair.substringAfter(',', "").toDoubleOrNull()
                if (lat == null || lon == null) null else runCatching { LatLon(lat, lon) }.getOrNull()
            }

    private fun micro(degrees: Double): Double = (degrees * 1e6).roundToLong() / 1e6
}
