package ostie.app

import android.graphics.PointF
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import ostie.core.grid.GridDisplay
import ostie.core.grid.GridLine
import ostie.core.grid.GridLines
import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import java.io.File

// The MGRS grid on the map (F-15). The core computes the lines; here they are chosen and drawn.

/** Whether the grid is shown: yes by default, and the choice survives a restart (D-48). */
class GridSetting(
    dir: File,
) {
    private val hidden = File(dir, "grid-hidden")

    var shown: Boolean
        get() = !hidden.exists()
        set(value) {
            if (value) hidden.delete() else hidden.createNewFile()
        }
}

/** The lines of a view, and the thinner ones that cut its 1 km squares in nine. */
data class Grid(
    val lines: List<GridLine> = emptyList(),
    val subLines: List<GridLine> = emptyList(),
)

// Wider than this, 10 km lines would be a mesh, then 100 km lines too.
private const val WIDEST_10_KM = 250_000.0
private const val WIDEST_100_KM = 1_500_000.0

/** The grid of the box, for a screen that shows `widthMeters` from its left edge to its right one. */
fun gridFor(
    southWest: LatLon,
    northEast: LatLon,
    widthMeters: Double,
): Grid {
    if (widthMeters > WIDEST_100_KM) return Grid()
    return try {
        when (GridDisplay.levelFor(widthMeters)) {
            GridDisplay.Level.FULL_MGRS -> {
                val step = if (widthMeters > WIDEST_10_KM) 100_000 else 10_000
                Grid(GridLines.lines(southWest, northEast, step))
            }
            GridDisplay.Level.KM_SQUARES -> Grid(GridLines.lines(southWest, northEast, 1_000))
            GridDisplay.Level.KEYPAD ->
                Grid(GridLines.lines(southWest, northEast, 1_000), GridLines.keypadLines(southWest, northEast))
        }
    } catch (e: IllegalArgumentException) {
        // A view tilted to the horizon, or across the antimeridian: too much to draw, or no box.
        Grid()
    }
}

private const val GRID_SOURCE = "ostie-grid"
private const val SUB_GRID_SOURCE = "ostie-subgrid"
private const val LABEL = "label"
private const val COLOR = "#14213D"

// Lines go this far beyond the screen, so that a drag does not show a map without grid.
private const val MARGIN = 0.25

/** The empty grid layers: added before the points, so it is drawn under them. */
fun Style.addGrid() {
    for ((id, width, opacity) in listOf(Triple(SUB_GRID_SOURCE, 0.8f, 0.5f), Triple(GRID_SOURCE, 1.2f, 0.65f))) {
        addSource(GeoJsonSource(id))
        addLayer(
            LineLayer("$id-layer", id).withProperties(
                PropertyFactory.lineColor(COLOR),
                PropertyFactory.lineWidth(width),
                PropertyFactory.lineOpacity(opacity),
            ),
        )
    }
    addLayer(
        SymbolLayer("$GRID_SOURCE-labels", GRID_SOURCE).withProperties(
            PropertyFactory.textField(Expression.get(LABEL)),
            // The only fonts shipped with the app.
            PropertyFactory.textFont(arrayOf("NotoSans-Regular")),
            PropertyFactory.textSize(14f),
            PropertyFactory.textColor(COLOR),
            PropertyFactory.textHaloColor("#FFFFFF"),
            PropertyFactory.textHaloWidth(2f),
            PropertyFactory.symbolPlacement(Property.SYMBOL_PLACEMENT_LINE),
            PropertyFactory.symbolSpacing(220f),
            // Upright on every line: a number is read, not followed.
            PropertyFactory.textRotationAlignment(Property.TEXT_ROTATION_ALIGNMENT_VIEWPORT),
        ),
    )
}

/** Draws the grid of what the map shows now, or clears it when it is hidden. */
fun MapLibreMap.drawGrid(
    widthPx: Int,
    heightPx: Int,
    shown: Boolean,
) {
    val style = style ?: return
    val grid = if (shown) visibleGrid(widthPx, heightPx) else Grid()
    style.getSourceAs<GeoJsonSource>(GRID_SOURCE)?.setGeoJson(gridFeatures(grid.lines))
    style.getSourceAs<GeoJsonSource>(SUB_GRID_SOURCE)?.setGeoJson(gridFeatures(grid.subLines))
}

private fun MapLibreMap.visibleGrid(
    widthPx: Int,
    heightPx: Int,
): Grid {
    fun at(x: Float) = projection.fromScreenLocation(PointF(x, heightPx / 2f)).let { LatLon(it.latitude, it.longitude) }
    val seen = projection.visibleRegion.latLngBounds
    val north = seen.latitudeNorth
    val south = seen.latitudeSouth
    val latMargin = (north - south) * MARGIN
    val lonMargin = (seen.longitudeEast - seen.longitudeWest) * MARGIN
    // Beyond the poles or the antimeridian there is no LatLon: then there is no grid.
    return runCatching {
        gridFor(
            LatLon((south - latMargin).coerceAtLeast(-90.0), (seen.longitudeWest - lonMargin).coerceAtLeast(-180.0)),
            LatLon((north + latMargin).coerceAtMost(90.0), (seen.longitudeEast + lonMargin).coerceAtMost(180.0)),
            UtmProjection.distanceMeters(at(0f), at(widthPx.toFloat())),
        )
    }.getOrDefault(Grid())
}

private fun gridFeatures(lines: List<GridLine>): FeatureCollection =
    FeatureCollection.fromFeatures(
        lines.map { line ->
            val geometry = LineString.fromLngLats(line.points.map { Point.fromLngLat(it.lon, it.lat) })
            Feature.fromGeometry(geometry).also { it.addStringProperty(LABEL, line.label) }
        },
    )
