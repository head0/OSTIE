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
)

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

    /** Reads `catalogue.json`. Throws [IllegalArgumentException] if it is not a version 1 catalogue. */
    fun parse(text: String): Catalogue {
        val catalogue = json.decodeFromString(Catalogue.serializer(), text)
        require(catalogue.format == FORMAT) { "Not an OSTIE map catalogue" }
        require(catalogue.version == VERSION) { "Unsupported catalogue version: ${catalogue.version}" }
        return catalogue
    }
}

/**
 * Default values of the map settings, kept in one place (D-24): a fork changes them here, and the
 * settings screen will let a user change them without a new version.
 */
object MapSettings {
    const val CATALOGUE_URL = "https://github.com/head0/OSTIE-Maps/releases/latest/download/catalogue.json"
    const val DEFAULT_REGION_ID = "luxembourg"
}
