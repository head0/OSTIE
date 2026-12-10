package ostie.core

import ostie.core.grid.LatLon
import ostie.core.grid.UtmProjection
import kotlin.math.abs

/**
 * Lines and areas drawn by hand (F-20, block L1). They use only what format version 1 defines
 * (`docs/formats/objects.md`): kinds `line` and `area`, fields `name`, `colour` and `path.<n>`. The
 * length and the surface are computed each time, never stored.
 */
object Shapes {
    /** How many points a shape needs: an area encloses nothing with fewer than three. */
    fun minPoints(kind: String): Int = if (kind == Kinds.AREA) 3 else 2

    /** In metres; an area also counts the side from its last point back to its first. */
    fun length(
        points: List<LatLon>,
        closed: Boolean,
    ): Double {
        if (points.size < 2) return 0.0
        val sides = points.zipWithNext { a, b -> UtmProjection.distanceMeters(a, b) }.sum()
        return if (closed) sides + UtmProjection.distanceMeters(points.last(), points.first()) else sides
    }

    /** In square metres: the points projected in the UTM zone of the first one, then the shoelace formula. */
    fun surface(points: List<LatLon>): Double {
        if (points.size < 3) return 0.0
        val zone = UtmProjection.zoneOf(points.first())
        val xy = points.map { UtmProjection.toUtm(it, zone) }
        val twice =
            xy.indices.sumOf { i ->
                xy[i].easting * xy[(i + 1) % xy.size].northing -
                    xy[(i + 1) % xy.size].easting * xy[i].northing
            }
        return abs(twice) / 2
    }

    /** Writes a finished shape as one creation event, private like every new object (D-06). */
    fun save(
        session: Session,
        kind: String,
        name: String,
        colour: String,
        points: List<LatLon>,
    ): ObjectId {
        require(kind == Kinds.LINE || kind == Kinds.AREA) { "Only a line or an area is drawn" }
        require(colour in Colours.all) { "A colour of the format's table: $colour" }
        require(points.size >= minPoints(kind)) { "A $kind needs ${minPoints(kind)} points" }
        return session.createObject(
            kind,
            mapOf(Fields.NAME to name, Fields.COLOUR to colour, LinePath.field(0) to LinePath.encode(points)),
        )
    }
}
