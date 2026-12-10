package ostie.app

import androidx.annotation.StringRes
import ostie.core.map.MapLook
import java.io.File

/**
 * One chosen view for all the maps (D-64 points 5 and 6, D-72): it replaces the look of each map
 * (D-55), whose saved values are left in the maps' index, unread.
 */
enum class MapViewMode(
    @StringRes val label: Int,
) {
    MAP(R.string.view_map),
    PHOTO(R.string.view_photo),
    LINES_OVER_PHOTO(R.string.view_lines_over_photo),
    SEE_THROUGH(R.string.view_see_through),
}

/**
 * The order and look of the maps in `mode`. `vectors` says, top map first, which maps are drawn
 * (the others are photos, cut out of a source). Returns the indexes into `vectors`, lowest first, as
 * the style draws them; inside each kind the maps keep their order (*Show first*). `alpha` is how much
 * of the photo is seen in the see-through view, in percent.
 */
fun arrange(
    vectors: List<Boolean>,
    mode: MapViewMode,
    alpha: Int,
): List<Pair<Int, MapLook>> {
    val drawn = vectors.indices.filter { vectors[it] }
    val photos = vectors.indices.filter { !vectors[it] }
    val (top, bottom, look) =
        when (if (photos.isEmpty()) MapViewMode.MAP else mode) {
            MapViewMode.MAP -> Triple(drawn, photos, MapLook())
            MapViewMode.PHOTO -> Triple(photos, drawn, MapLook())
            MapViewMode.LINES_OVER_PHOTO -> Triple(drawn, photos, MapLook(linesOnly = true))
            MapViewMode.SEE_THROUGH -> Triple(photos, drawn, MapLook(opacity = alpha / 100.0))
        }
    return bottom.reversed().map { it to MapLook() } + top.reversed().map { it to look }
}

/** The next view, for Volume − short; `null` without a photo, where the map is the only view. */
fun nextView(
    mode: MapViewMode,
    hasPhoto: Boolean,
): MapViewMode? = if (hasPhoto) MapViewMode.entries[(mode.ordinal + 1) % MapViewMode.entries.size] else null

/** The view, the relief and the contours, kept after a restart. The see-through percent is [SeeThroughOwnSetting]. */
class MapViewSetting(
    dir: File,
) {
    private val file = File(dir, "map-view")
    private val noRelief = File(dir, "no-relief")
    private val noContours = File(dir, "no-contours")

    var mode: MapViewMode =
        file
            .takeIf { it.exists() }
            ?.readText()
            ?.trim()
            ?.let { name -> MapViewMode.entries.firstOrNull { it.name == name } } ?: MapViewMode.MAP
        set(value) {
            file.writeText(value.name)
            field = value
        }

    var relief: Boolean = !noRelief.exists()
        set(value) {
            if (value) noRelief.delete() else noRelief.createNewFile()
            field = value
        }

    var contours: Boolean = !noContours.exists()
        set(value) {
            if (value) noContours.delete() else noContours.createNewFile()
            field = value
        }
}

/** What the Map panel shows and changes (D-64 point 6). */
data class MapLayers(
    val view: MapViewMode,
    val alpha: Int,
    val grid: Boolean,
    val relief: Boolean,
    val contours: Boolean,
    val hasPhoto: Boolean,
)

/** The lines of the Map panel, top to bottom. */
sealed interface LayerLine {
    data class View(
        val mode: MapViewMode,
    ) : LayerLine

    /** How much of the photo is seen: left and right by 10 %. */
    data object Alpha : LayerLine

    data object Grid : LayerLine

    data object Relief : LayerLine

    data object Contours : LayerLine

    data object KeepArea : LayerLine

    data object AllMyMaps : LayerLine
}

fun layerLines(l: MapLayers): List<LayerLine> =
    (if (l.hasPhoto) MapViewMode.entries else listOf(MapViewMode.MAP)).map { LayerLine.View(it) } +
        listOfNotNull(LayerLine.Alpha.takeIf { l.view == MapViewMode.SEE_THROUGH && l.hasPhoto }) +
        listOf(LayerLine.Grid, LayerLine.Relief, LayerLine.Contours, LayerLine.KeepArea, LayerLine.AllMyMaps)
