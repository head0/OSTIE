package ostie.core.grid

import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** Range rings around a point (F-19): circles at round distances. */
object RangeRings {
    /** The largest round distance (1, 2 or 5 times a power of ten) not above `meters`; 1 m at least. */
    fun step(meters: Double): Double {
        if (meters < 1) return 1.0
        val unit = 10.0.pow(floor(log10(meters)))
        val times = meters / unit
        return unit *
            when {
                times >= 5 -> 5
                times >= 2 -> 2
                else -> 1
            }
    }

    /** The circle `meters` away from `center`, as a closed line (last point = first point). */
    fun ring(
        center: LatLon,
        meters: Double,
        points: Int = 72,
    ): List<LatLon> = (0..points).map { UtmProjection.destination(center, it % points * 360.0 / points, meters) }
}
