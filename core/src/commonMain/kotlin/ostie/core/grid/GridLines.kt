package ostie.core.grid

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * One line of the MGRS grid (F-15), as a polyline ready to draw.
 *
 * @property zone the UTM zone the line belongs to; it never leaves that zone.
 * @property value the UTM coordinate the line sits on, in metres: its easting for an
 * [Kind.EASTING] line, its northing for a [Kind.NORTHING] line (with the 10 000 km false
 * northing south of the equator, as in [Utm]).
 * @property label what to write on the line. For 1 km and 10 km lines, the two-digit kilometre
 * number of the short reference (`47` in `47 12`, see [ShortRef]). For 100 km lines, the letter
 * that starts there: the column letter of the square east of an easting line, the row letter of
 * the square north of a northing line (`K` and `V` for `32U KV`).
 * @property points the line from south to north, or from west to east. Drawn as straight
 * segments on a Mercator map, it stays within about a metre of the true line.
 */
data class GridLine(
    val kind: Kind,
    val zone: Int,
    val value: Int,
    val label: String,
    val points: List<LatLon>,
) {
    enum class Kind {
        /** Constant easting: runs south to north. */
        EASTING,

        /** Constant northing: runs west to east. */
        NORTHING,
    }
}

/** A limit between two UTM zones: [points] run south to north along the meridian [lon]. */
data class ZoneJunction(
    val lon: Double,
    val points: List<LatLon>,
)

/** The MGRS grid lines of a view (F-15). Geometry only: drawing them is the app's job. */
object GridLines {
    /** More lines than this in one view would be unreadable and slow: the request is refused. */
    const val MAX_LINES = 300

    /**
     * A straight UTM line is slightly curved on a Mercator map. With a vertex every 2 km the gap
     * between the drawn segments and the true line stays under a metre up to 84° N.
     */
    private const val MAX_VERTEX_SPACING = 2_000.0

    /** Line ends are placed on the zone or view edge to this accuracy, in metres along the line. */
    private const val EDGE_ACCURACY = 0.01

    /** Latitudes where the hemisphere or the layout of the zones changes (Norway, Svalbard). */
    private val LAYOUT_LATITUDES = doubleArrayOf(-80.0, 0.0, 56.0, 64.0, 72.0, 84.0)

    /**
     * The grid lines every [stepMeters] (100 000, 10 000 or 1 000) inside the box. Each line is cut
     * where its UTM zone ends, Norway and Svalbard exceptions included, so a view across a zone
     * edge gets two sets of lines that meet at the meridian without lining up.
     *
     * Limits: the box must not cross the antimeridian (ask for two boxes); nothing is returned
     * south of 80° S or north of 84° N (UPS is not handled); a piece of line shorter than an
     * eighth of the view, in a corner, may be left out.
     *
     * @throws IllegalArgumentException if the step is not one of the three, or if the box would
     * hold more than [MAX_LINES] lines (zoom in, or ask for a larger step).
     */
    fun lines(
        southWest: LatLon,
        northEast: LatLon,
        stepMeters: Int,
    ): List<GridLine> {
        require(stepMeters == 100_000 || stepMeters == 10_000 || stepMeters == 1_000) {
            "Grid step must be 100 000, 10 000 or 1 000 m: $stepMeters"
        }
        val step = stepMeters.toDouble()
        return build(southWest, northEast, { roundValues(it, step) }) { extent, kind, value ->
            when {
                stepMeters != 100_000 -> kilometres(value)
                kind == GridLine.Kind.EASTING -> MgrsGrid.columnLetter(extent.zone, value.toDouble()).toString()
                else -> MgrsGrid.rowLetter(extent.zone, value.toDouble()).toString()
            }
        }
    }

    /**
     * The lines that cut each 1 km square into the nine sub-squares of [Keypad], without labels.
     * They sit 334 and 667 m into the square, where the key of a position changes. Same cuts and
     * limits as [lines].
     */
    fun keypadLines(
        southWest: LatLon,
        northEast: LatLon,
    ): List<GridLine> =
        build(southWest, northEast, { range ->
            (roundValues(range, 1_000.0, 334) + roundValues(range, 1_000.0, 667)).sorted()
        }) { _, _, _ -> "" }

    /**
     * The limits between two UTM zones inside the box, as straight meridians: the seam of a paper
     * map. Norway and Svalbard are handled (no limit at 6° E between 56° N and 64° N). A limit that
     * stops at a layout latitude comes back in pieces.
     */
    fun zoneJunctions(
        southWest: LatLon,
        northEast: LatLon,
    ): List<ZoneJunction> {
        require(southWest.lat <= northEast.lat && southWest.lon <= northEast.lon) { "Box corners are swapped" }
        val found = mutableListOf<ZoneJunction>()
        for ((bottom, top) in LAYOUT_LATITUDES.toList().zipWithNext()) {
            val south = max(southWest.lat, bottom)
            val north = min(northEast.lat, top)
            if (south >= north) continue
            val middle = (south + north) / 2
            // Between two layout latitudes the zone limits are meridians, all multiples of 3°.
            var lon = (floor(southWest.lon / 3) + 1) * 3
            while (lon < northEast.lon) {
                val west = UtmProjection.zoneOf(LatLon(middle, lon - 0.001))
                if (west != UtmProjection.zoneOf(LatLon(middle, lon + 0.001))) {
                    val before = found.lastOrNull { it.lon == lon && it.points.last().lat == south }
                    if (before == null) {
                        found += ZoneJunction(lon, listOf(LatLon(south, lon), LatLon(north, lon)))
                    } else {
                        found[found.indexOf(before)] = ZoneJunction(lon, before.points + LatLon(north, lon))
                    }
                }
                lon += 3
            }
        }
        return found
    }

    private fun build(
        southWest: LatLon,
        northEast: LatLon,
        values: (ClosedFloatingPointRange<Double>) -> List<Int>,
        label: (Extent, GridLine.Kind, Int) -> String,
    ): List<GridLine> {
        require(southWest.lat <= northEast.lat && southWest.lon <= northEast.lon) { "Box corners are swapped" }
        val box =
            Box(
                south = max(southWest.lat, LAYOUT_LATITUDES.first()),
                west = southWest.lon,
                north = min(northEast.lat, LAYOUT_LATITUDES.last()),
                east = northEast.lon,
            )
        if (box.south > box.north) return emptyList()

        val extents = extents(box)
        val count = extents.sumOf { values(it.eastings).size + values(it.northings).size }
        require(count <= MAX_LINES) { "Too many grid lines for this view: $count" }

        val found = mutableListOf<GridLine>()
        for (x in extents) {
            for (easting in values(x.eastings)) {
                val pieces = trace(box, x, x.northings) { Utm(x.zone, x.north, easting.toDouble(), it) }
                val text = if (pieces.isEmpty()) continue else label(x, GridLine.Kind.EASTING, easting)
                pieces.mapTo(found) { GridLine(GridLine.Kind.EASTING, x.zone, easting, text, it) }
            }
            for (northing in values(x.northings)) {
                val pieces = trace(box, x, x.eastings) { Utm(x.zone, x.north, it, northing.toDouble()) }
                val text = if (pieces.isEmpty()) continue else label(x, GridLine.Kind.NORTHING, northing)
                pieces.mapTo(found) { GridLine(GridLine.Kind.NORTHING, x.zone, northing, text, it) }
            }
        }
        return found
    }

    private class Box(
        val south: Double,
        val west: Double,
        val north: Double,
        val east: Double,
    )

    /** The part of the box that lies in one zone and one hemisphere, as a range of UTM coordinates. */
    private class Extent(
        val zone: Int,
        val north: Boolean,
    ) {
        var eastings = Double.MAX_VALUE..-Double.MAX_VALUE
        var northings = Double.MAX_VALUE..-Double.MAX_VALUE

        fun include(
            lat: Double,
            lon: Double,
        ) {
            val u = UtmProjection.toUtm(LatLon(lat, lon), zone)
            // The equator belongs to both hemispheres: 0 in the north, 10 000 km in the south.
            val northing = if (u.north == north) u.northing else u.northing + 10_000_000
            eastings = min(eastings.start, u.easting)..max(eastings.endInclusive, u.easting)
            northings = min(northings.start, northing)..max(northings.endInclusive, northing)
        }
    }

    /**
     * Walks the box cell by cell (between two layout latitudes the zone edges are plain meridians,
     * all multiples of 3°) and gathers, for each zone and hemisphere met, the UTM range it covers.
     */
    private fun extents(box: Box): List<Extent> {
        val found = LinkedHashMap<Pair<Int, Boolean>, Extent>()
        for ((bottom, top) in LAYOUT_LATITUDES.toList().zipWithNext()) {
            val south = max(box.south, bottom)
            val north = min(box.north, top)
            if (south >= north) continue
            var west = box.west
            while (true) {
                val east = min(box.east, (floor(west / 3) + 1) * 3)
                val zone = UtmProjection.zoneOf(LatLon((south + north) / 2, (west + east) / 2))
                val extent = found.getOrPut(zone to (bottom >= 0)) { Extent(zone, bottom >= 0) }
                // Eastings are widest on the corners; northings also need the point nearest the
                // central meridian, where a parallel is lowest in the grid.
                val nearCentre = (zone * 6.0 - 183).coerceIn(west, east)
                for (lat in listOf(south, north)) {
                    for (lon in listOf(west, nearCentre, east)) extent.include(lat, lon)
                }
                if (east >= box.east) break
                west = east
            }
        }
        return found.values.toList()
    }

    private fun roundValues(
        range: ClosedFloatingPointRange<Double>,
        step: Double,
        offset: Int = 0,
    ): List<Int> {
        val first = ceil((range.start - offset) / step).toLong()
        val last = floor((range.endInclusive - offset) / step).toLong()
        return (first..last).map { (it * step).toInt() + offset }
    }

    /**
     * Follows one line along [along] and returns the pieces of it that are inside the box and
     * inside the zone. [at] gives the UTM point for a value of the coordinate that varies.
     */
    private fun trace(
        box: Box,
        extent: Extent,
        along: ClosedFloatingPointRange<Double>,
        at: (Double) -> Utm,
    ): List<List<LatLon>> {
        fun inside(p: LatLon) =
            p.lat in box.south..box.north &&
                p.lon in box.west..box.east &&
                (p.lat >= 0) == extent.north &&
                UtmProjection.zoneOf(p) == extent.zone

        /** The last point still inside between an inside and an outside value, found by halving. */
        fun edge(
            insideValue: Double,
            outsideValue: Double,
        ): LatLon {
            var a = insideValue
            var b = outsideValue
            while (abs(b - a) > EDGE_ACCURACY) {
                val middle = (a + b) / 2
                if (inside(UtmProjection.toLatLon(at(middle)))) a = middle else b = middle
            }
            return UtmProjection.toLatLon(at(a))
        }

        val length = along.endInclusive - along.start
        // At least 8 steps, so a short line across a small view is not stepped over.
        val steps = max(8, ceil(length / MAX_VERTEX_SPACING).toInt())
        val pieces = mutableListOf<List<LatLon>>()
        var piece: MutableList<LatLon>? = null
        var previous = along.start
        for (i in 0..steps) {
            val value = along.start + length * i / steps
            val p = UtmProjection.toLatLon(at(value))
            if (inside(p)) {
                if (piece == null) {
                    piece = mutableListOf()
                    if (i > 0) piece += edge(value, previous)
                }
                piece += p
            } else if (piece != null) {
                piece += edge(previous, value)
                pieces += piece
                piece = null
            }
            previous = value
        }
        if (piece != null) pieces += piece
        return pieces.filter { it.size >= 2 }
    }

    /** `47` for 547 000 m: the two digits read on a map margin and used by the short reference. */
    private fun kilometres(meters: Int): String = (meters / 1000 % 100).toString().padStart(2, '0')
}
