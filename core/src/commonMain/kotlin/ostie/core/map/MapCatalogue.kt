package ostie.core.map

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A file that goes with a map: where to get it, and how to check it. */
@Serializable
data class CatalogueFile(
    val file: String,
    val url: String,
    val bytes: Long,
    val sha256: String,
)

/** One downloadable map of the catalogue. Format: `docs/formats/map-catalogue.md`. */
@Serializable
data class CatalogueEntry(
    val id: String,
    val name: String,
    val file: String,
    val url: String,
    val bytes: Long,
    val sha256: String,
    val bbox: List<Double>,
    val maxzoom: Int,
    /** Places, streets and house numbers of the region, for the search (F-21). Absent in older catalogues. */
    val names: CatalogueFile? = null,
    /** Elevation of the region, for the hillshade and the terrain tools (D-19). Absent in older catalogues. */
    val relief: CatalogueFile? = null,
    /** Contour lines of the region (D-31). Absent in older catalogues and for regions without an elevation source. */
    val contours: CatalogueFile? = null,
) {
    /** Everything downloaded with the map, as shown before downloading. */
    val downloadBytes: Long
        get() = bytes + listOfNotNull(names, relief, contours).sumOf { it.bytes }
}

/** The list of ready-made maps the app offers (D-23). */
@Serializable
data class Catalogue(
    val format: String,
    val version: String,
    val build: String,
    val attribution: String,
    val regions: List<CatalogueEntry>,
    val world: CatalogueEntry? = null,
) {
    /** Index of the region offered first: `preferredId` if the catalogue has it, else the first one. */
    fun defaultIndex(preferredId: String = MapSettings.DEFAULT_REGION_ID): Int =
        regions.indexOfFirst { it.id == preferredId }.coerceAtLeast(0)
}

object MapCatalogue {
    const val FORMAT = "ostie-map-catalogue"
    const val VERSION = "1"

    // A newer catalogue may add keys; an older app must still read it (format rules).
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Reads `catalogue.json`. Throws [IllegalArgumentException] if it is not a version 1 catalogue.
     * A catalogue can come from any address (D-24): a region whose map file name is not a plain
     * name is left out, and a names, relief or contours file with such a name is ignored.
     */
    fun parse(text: String): Catalogue {
        val catalogue = json.decodeFromString(Catalogue.serializer(), text)
        require(catalogue.format == FORMAT) { "Not an OSTIE map catalogue" }
        require(catalogue.version == VERSION) { "Unsupported catalogue version: ${catalogue.version}" }
        val regions =
            catalogue.regions
                .filter { isPlainFileName(it.file) }
                .map { region ->
                    region.copy(
                        names = region.names?.takeIf { isPlainFileName(it.file) },
                        relief = region.relief?.takeIf { isPlainFileName(it.file) },
                        contours = region.contours?.takeIf { isPlainFileName(it.file) },
                    )
                }
        return catalogue.copy(regions = regions, world = catalogue.world?.takeIf { isPlainFileName(it.file) })
    }

    /**
     * True for a file name the app can store as is: no folder in it, no way out of its own folder
     * ("../"), not hidden. The app saves downloads under the name the catalogue gives.
     */
    fun isPlainFileName(name: String): Boolean =
        name.isNotBlank() && !name.startsWith(".") && name.none { it == '/' || it == '\\' || it.code < 32 }
}

/**
 * Default values of the map settings, kept in one place (D-24): a fork changes them here, and the
 * settings screen will let a user change them without a new version.
 */
object MapSettings {
    const val CATALOGUE_URL = "https://github.com/head0/OSTIE-Maps/releases/latest/download/catalogue.json"
    const val DEFAULT_REGION_ID = "luxembourg"
}
