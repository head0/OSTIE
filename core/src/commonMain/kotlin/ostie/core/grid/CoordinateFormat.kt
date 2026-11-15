package ostie.core.grid

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * How a position is written (F-23). MGRS stays the reference grid (D-10): this only changes the
 * text shown, copied or shared. Every text written here is read back by the search (F-21).
 */
enum class CoordinateFormat {
    /** `32U KV 92814 99399`, to the metre. */
    MGRS,

    /** `49.61160, 6.13190`: latitude then longitude, five decimals (about one metre). */
    DECIMAL,

    /** `49°36'41.76"N 6°07'54.84"E`: hundredths of a second (about 30 cm). */
    DMS,
    ;

    fun format(p: LatLon): String =
        when (this) {
            // Beyond 84° N or 80° S, MGRS switches to UPS, not handled: decimal degrees instead.
            MGRS -> runCatching { Mgrs.from(p).format() }.getOrElse { DECIMAL.format(p) }
            DECIMAL -> "${decimal(p.lat)}, ${decimal(p.lon)}"
            DMS -> "${dms(p.lat, 'N', 'S')} ${dms(p.lon, 'E', 'W')}"
        }
}

private fun decimal(degrees: Double): String {
    val n = (abs(degrees) * 100_000).roundToLong()
    val sign = if (degrees < 0 && n != 0L) "-" else ""
    return "$sign${n / 100_000}.${(n % 100_000).toString().padStart(5, '0')}"
}

private fun dms(
    degrees: Double,
    positive: Char,
    negative: Char,
): String {
    // Counted in hundredths of a second, so rounding never shows 60 seconds or 60 minutes.
    val n = (abs(degrees) * 360_000).roundToLong()
    val minutes = (n / 6000 % 60).toString().padStart(2, '0')
    val seconds = (n % 6000 / 100).toString().padStart(2, '0')
    val hundredths = (n % 100).toString().padStart(2, '0')
    return "${n / 360_000}°$minutes'$seconds.$hundredths\"${if (degrees < 0) negative else positive}"
}
