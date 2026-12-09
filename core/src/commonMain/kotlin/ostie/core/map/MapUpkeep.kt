package ostie.core.map

/** The four files a region can have on the phone, by the name the index records them under. */
object MapPart {
    const val MAP = "map"
    const val NAMES = "names"
    const val RELIEF = "relief"
    const val CONTOURS = "contours"
    val ALL = listOf(MAP, NAMES, RELIEF, CONTOURS)
}

/** The files the catalogue offers for this region, by part. */
fun CatalogueEntry.parts(): Map<String, CatalogueFile> =
    listOfNotNull(
        MapPart.MAP to CatalogueFile(file, url, bytes, sha256),
        names?.let { MapPart.NAMES to it },
        relief?.let { MapPart.RELIEF to it },
        contours?.let { MapPart.CONTOURS to it },
    ).toMap()

/** What an installation records: the checksum of each file the catalogue offered (D-53). */
fun CatalogueEntry.shas(): Map<String, String> = parts().mapValues { it.value.sha256 }

/** The parts the region was meant to have and that are not on the phone (`present`). Unknown origin: none. */
fun InstalledMap.missing(present: Set<String>): List<String> =
    MapPart.ALL.filter { catalogued?.containsKey(it) == true && it !in present }

/**
 * True when the catalogue offers a file the installed copy does not have the checksum of. A map
 * of unknown origin (no checksums recorded) and an offline catalogue (`null`) never say so.
 */
fun InstalledMap.updateAvailable(entry: CatalogueEntry?): Boolean {
    val installed = catalogued ?: return false
    return entry != null && entry.shas().any { (part, sha) -> installed[part] != sha }
}

/**
 * The missing files that can be fetched without touching the rest: those the catalogue still has
 * with the checksum of the installed copy. Nothing when a newer version is out, so that two
 * versions never end up in one region: the update downloads the region again.
 */
fun InstalledMap.toFetch(
    present: Set<String>,
    entry: CatalogueEntry?,
): Map<String, CatalogueFile> {
    if (entry == null || updateAvailable(entry)) return emptyMap()
    val offered = entry.parts()
    return missing(present).filter { it in offered }.associateWith { offered.getValue(it) }
}

/**
 * Fetches `parts` one after the other with `fetch` (`true` when the file arrived and is right).
 * One that fails does not stop the others; returns the parts that did not arrive.
 */
suspend fun fetchParts(
    parts: Map<String, CatalogueFile>,
    fetch: suspend (String, CatalogueFile) -> Boolean,
): List<String> = parts.filter { (part, file) -> !fetch(part, file) }.keys.toList()

/** The weight on the phone of a map: its files added up. `sizeOf` gives a part's size, `null` if absent. */
fun weightOf(sizeOf: (String) -> Long?): Long = MapPart.ALL.sumOf { sizeOf(it) ?: 0L }
