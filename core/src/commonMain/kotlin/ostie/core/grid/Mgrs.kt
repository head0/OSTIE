package ostie.core.grid

import kotlin.math.floor

/**
 * Full MGRS reference, to the metre: zone, latitude band, 100 km square,
 * then 5 easting digits and 5 northing digits within that square.
 *
 * Example: `32U KV 92814 99399` (Luxembourg City).
 * As is customary, metres are truncated, not rounded.
 */
data class Mgrs(
    val zone: Int,
    val band: Char,
    val column: Char,
    val row: Char,
    val easting: Int,
    val northing: Int,
) {
    init {
        require(zone in 1..60) { "Invalid zone: $zone" }
        require(easting in 0..99_999 && northing in 0..99_999) { "Digits outside the 100 km square" }
    }

    /** 100 km square, e.g. "32UKV". The zone takes two digits ("05VMF"), as GEOTRANS and GeographicLib write it. */
    val square100km: String get() = "${zone.toString().padStart(2, '0')}$band$column$row"

    fun format(digits: Int = 5): String {
        require(digits in 0..5)
        val zoneBand = "${zone.toString().padStart(2, '0')}$band"
        if (digits == 0) return "$zoneBand $column$row"
        val div = pow10(5 - digits)
        val e = (easting / div).toString().padStart(digits, '0')
        val n = (northing / div).toString().padStart(digits, '0')
        return "$zoneBand $column$row $e $n"
    }

    override fun toString() = format()

    fun toLatLon(): LatLon = UtmProjection.toLatLon(MgrsGrid.toUtm(this))

    companion object {
        private fun pow10(n: Int): Int = (1..n).fold(1) { acc, _ -> acc * 10 }

        fun from(p: LatLon): Mgrs = MgrsGrid.fromUtm(UtmProjection.toUtm(p), p.lat)

        /** Reads "32UKV9281499399" or "32U KV 92814 99399" (precision from 0 to 5 digits). */
        fun parse(text: String): Mgrs {
            val s = text.replace(" ", "").uppercase()
            val m =
                Regex("^(\\d{1,2})([C-HJ-NP-X])([A-HJ-NP-Z])([A-HJ-NP-V])(\\d*)$").matchEntire(s)
                    ?: throw IllegalArgumentException("Unreadable MGRS reference: '$text'")
            val (zone, band, col, row, digits) = m.destructured
            require(digits.length % 2 == 0 && digits.length <= 10) { "Invalid number of digits: '$text'" }
            val half = digits.length / 2
            val scale = pow10(5 - half)
            val e = if (half == 0) 0 else digits.substring(0, half).toInt() * scale
            val n = if (half == 0) 0 else digits.substring(half).toInt() * scale
            return Mgrs(zone.toInt(), band[0], col[0], row[0], e, n)
        }
    }
}

internal object MgrsGrid {
    private const val BANDS = "CDEFGHJKLMNPQRSTUVWXX"
    private val COLUMN_SETS = arrayOf("ABCDEFGH", "JKLMNPQR", "STUVWXYZ")
    private val ROW_SETS = arrayOf("ABCDEFGHJKLMNPQRSTUV", "FGHJKLMNPQRSTUVABCDE")

    fun bandOf(lat: Double): Char {
        require(lat >= -80 && lat <= 84) { "MGRS outside UTM (latitude $lat): UPS not handled" }
        return BANDS[floor(lat / 8 + 10).toInt().coerceIn(0, BANDS.length - 1)]
    }

    private fun bandBottomLat(band: Char): Double {
        val index = BANDS.indexOf(band)
        require(index >= 0) { "Invalid band: $band" }
        return (index - 10) * 8.0
    }

    fun fromUtm(
        u: Utm,
        lat: Double,
    ): Mgrs {
        val e = floor(u.easting % 100_000).toInt()
        val n = floor(u.northing % 100_000).toInt()
        return Mgrs(u.zone, bandOf(lat), columnLetter(u.zone, u.easting), rowLetter(u.zone, u.northing), e, n)
    }

    /** Column letter of the 100 km square holding this UTM easting. */
    fun columnLetter(
        zone: Int,
        easting: Double,
    ): Char = COLUMN_SETS[(zone - 1) % 3][floor(easting / 100_000).toInt() - 1]

    /** Row letter of the 100 km square holding this UTM northing. */
    fun rowLetter(
        zone: Int,
        northing: Double,
    ): Char = ROW_SETS[(zone - 1) % 2][floor(northing / 100_000).toInt() % 20]

    fun toUtm(m: Mgrs): Utm {
        val north = m.band >= 'N'
        val col = COLUMN_SETS[(m.zone - 1) % 3].indexOf(m.column) + 1
        val row = ROW_SETS[(m.zone - 1) % 2].indexOf(m.row)
        require(col >= 1 && row >= 0) { "100 km square does not match the zone: ${m.square100km}" }

        val easting = col * 100_000.0 + m.easting
        var northing = row * 100_000.0 + m.northing

        // Row letters repeat every 2 000 km: the latitude band resolves the ambiguity.
        val bandLat = bandBottomLat(m.band)
        val zoneCentralLon = (m.zone - 1) * 6.0 - 180 + 3
        val bandNorthing = UtmProjection.toUtm(LatLon(bandLat, zoneCentralLon), m.zone).northing
        val bandFloor = floor(bandNorthing / 100_000) * 100_000
        while (northing < bandFloor) northing += 2_000_000
        return Utm(m.zone, north, easting, northing)
    }
}
