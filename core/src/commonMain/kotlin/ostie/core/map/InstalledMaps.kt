package ostie.core.map

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import ostie.core.grid.LatLon

/**
 * A map kept on the phone (D-53). `stem` is the name of its files in the maps folder
 * (`<stem>.pmtiles`, `.names`, `.relief`, `.contours`): unique per installation, because MapLibre
 * crashes if a file it draws changes under the same name. `regionId` is the catalogue's, `null`
 * for a map opened from a file, cut from a tile source, or installed before this was kept.
 * `catalogued` is what the catalogue offered for the region when it was installed, as the checksum
 * of each file by part (`map`, `names`, `relief`, `contours`): it says what the region should have
 * and which version it is, without a network. `null` when unknown (same cases as `regionId`, and
 * regions installed before version 2 of the index).
 */
@Serializable
data class InstalledMap(
    val stem: String,
    val name: String,
    val regionId: String? = null,
    val catalogued: Map<String, String>? = null,
)

/**
 * The installed maps, top first: the one that comes first hides the others over its whole
 * rectangle. Kept as one small file in the maps folder (`docs/formats/maps-index.md`).
 * `retired` holds files that no longer belong to a map but may still be read by the style on
 * screen: they are deleted once the new style is up.
 */
@Serializable
data class MapIndex(
    val maps: List<InstalledMap> = emptyList(),
    val retired: List<String> = emptyList(),
    val version: Int = 2,
) {
    /** The new map goes on top; the earlier copy of the same region, if any, is replaced. */
    fun install(map: InstalledMap): MapIndex {
        val same = maps.filter { map.regionId != null && it.regionId == map.regionId }
        return copy(maps = listOf(map) + (maps - same.toSet()), retired = retired + same.map { it.stem })
    }

    fun putOnTop(stem: String): MapIndex {
        val map = maps.firstOrNull { it.stem == stem } ?: return this
        return copy(maps = listOf(map) + (maps - map))
    }

    fun delete(stem: String): MapIndex =
        if (maps.none { it.stem == stem }) {
            this
        } else {
            copy(
                maps = maps.filter { it.stem != stem },
                retired =
                    retired + stem,
            )
        }

    /** The retired files are gone. */
    fun deleted(): MapIndex = copy(retired = emptyList())

    /**
     * Brings the index in line with the folder: `onDisk` is each map file's stem and its time. A map
     * without its file leaves the list; a file the index does not know (a map installed before the
     * index existed) goes under the others, newest first, named by `nameOf(time)` (its date).
     */
    fun settle(
        onDisk: Map<String, Long>,
        nameOf: (Long) -> String,
    ): MapIndex {
        val kept = maps.filter { it.stem in onDisk }
        val known = maps.map { it.stem }.toSet() + retired
        val old =
            onDisk.entries
                .filter { it.key !in known }
                .sortedByDescending { it.value }
                .map { InstalledMap(it.key, nameOf(it.value)) }
        return copy(maps = kept + old, retired = retired.filter { it in onDisk })
    }

    fun encode(): String = JSON.encodeToString(serializer(), this)

    companion object {
        private val JSON =
            Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
            }

        /** An index that cannot be read is an empty one: the maps in the folder are then listed by date. */
        fun decode(text: String): MapIndex =
            try {
                JSON.decodeFromString(serializer(), text)
            } catch (e: IllegalArgumentException) {
                MapIndex()
            }
    }
}

/** The rectangle of an installed map, from its header. */
data class MapCoverage(
    val stem: String,
    val southWest: LatLon,
    val northEast: LatLon,
) {
    fun covers(p: LatLon) = p.lat in southWest.lat..northEast.lat && p.lon in southWest.lon..northEast.lon
}

/**
 * The answer of the uppermost map that covers `p` and has one (D-53), for a list ordered top first:
 * a map with no relief of its own leaves the point to the next one.
 */
fun <R : Any> List<MapCoverage>.firstAnswer(
    p: LatLon,
    answer: (MapCoverage) -> R?,
): R? = firstNotNullOfOrNull { if (it.covers(p)) answer(it) else null }
