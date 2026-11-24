package ostie.app

import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import ostie.core.Fields
import ostie.core.MapObject
import ostie.core.PointSymbols
import ostie.core.grid.LatLon

// What OSTIE draws on top of the map: each thing is a source named `id` and a layer `id-layer`.

/** Lines as MapLibre wants them. */
fun lineFeatures(lines: List<List<LatLon>>): FeatureCollection =
    FeatureCollection.fromFeatures(
        lines.map { line ->
            Feature.fromGeometry(LineString.fromLngLats(line.map { Point.fromLngLat(it.lon, it.lat) }))
        },
    )

/** One place, or nothing while `at` is `null`. */
fun dotFeature(at: LatLon?): FeatureCollection =
    FeatureCollection.fromFeatures(
        listOfNotNull(at?.let { Feature.fromGeometry(Point.fromLngLat(it.lon, it.lat)) }),
    )

/** A set of lines of one colour: the tracks, the measure. */
fun Style.addLine(
    id: String,
    color: String,
    width: Float,
    lines: FeatureCollection = lineFeatures(emptyList()),
) {
    addSource(GeoJsonSource(id, lines))
    addLayer(
        LineLayer("$id-layer", id).withProperties(
            PropertyFactory.lineColor(color),
            PropertyFactory.lineWidth(width),
        ),
    )
}

/** A round mark: my position, the navigation target. Hidden while `at` is `null`. */
fun Style.addDot(
    id: String,
    color: String,
    at: LatLon?,
) {
    addSource(GeoJsonSource(id, dotFeature(at)))
    addLayer(
        CircleLayer("$id-layer", id).withProperties(
            PropertyFactory.circleRadius(7f),
            PropertyFactory.circleColor(color),
            PropertyFactory.circleStrokeWidth(2f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
        ),
    )
}

private const val ICON = "icon"

/** The user's points, each drawn with its symbol (F-03). `density` is the screen's, for sharp images. */
fun Style.addPoints(
    id: String,
    points: List<MapObject>,
    density: Float,
) {
    for (symbol in PointSymbols.all) addImage(symbol.id, SymbolIcons.bitmap(symbol.id, null, density))
    addSource(GeoJsonSource(id, pointFeatures(points, density)))
    addLayer(
        SymbolLayer("$id-layer", id).withProperties(
            PropertyFactory.iconImage(Expression.get(ICON)),
            // Points are the user's own marks: never hidden to make room for another.
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
        ),
    )
}

/** The points with the name of their image; the image of a custom symbol is drawn when first met. */
fun Style.pointFeatures(
    points: List<MapObject>,
    density: Float,
): FeatureCollection =
    FeatureCollection.fromFeatures(
        points.mapNotNull { o ->
            val lat = o.lat ?: return@mapNotNull null
            val lon = o.lon ?: return@mapNotNull null
            val glyph = o.fields[Fields.GLYPH]
            val icon = SymbolIcons.imageName(o.fields[Fields.SYMBOL], glyph)
            if (getImage(icon) == null) addImage(icon, SymbolIcons.bitmap(PointSymbols.CUSTOM, glyph, density))
            Feature.fromGeometry(Point.fromLngLat(lon, lat)).also { it.addStringProperty(ICON, icon) }
        },
    )
