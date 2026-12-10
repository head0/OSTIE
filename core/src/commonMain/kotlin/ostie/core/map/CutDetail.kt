package ostie.core.map

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToLong

/** The detail of a zoom level in a cut, said in words from a wide view to a very fine one (D-62). */
enum class CutDetail {
    WIDE,
    AREA,
    GROUND,
    FINE,
    VERY_FINE,
    ;

    companion object {
        fun of(zoom: Int): CutDetail =
            when {
                zoom <= 9 -> WIDE
                zoom <= 12 -> AREA
                zoom <= 14 -> GROUND
                zoom <= 16 -> FINE
                else -> VERY_FINE
            }

        /** Ground metres per point of a 256-point tile at this zoom and latitude: whole metres from 10 up, tenths below. */
        fun metresPerPoint(
            zoom: Int,
            latitude: Double,
        ): Double {
            val m = EQUATOR_METRES * cos(latitude * PI / 180) / 2.0.pow(zoom) / 256
            return if (m >= 10) m.roundToLong().toDouble() else (m * 10).roundToLong() / 10.0
        }

        private const val EQUATOR_METRES = 40_075_016.686
    }
}
