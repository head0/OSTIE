package ostie.core.grid

import kotlin.math.floor

/**
 * Référence MGRS complète, au mètre : fuseau, bande de latitude, carré de 100 km,
 * puis 5 chiffres d'abscisse et 5 d'ordonnée dans ce carré.
 *
 * Exemple : `32U KV 92814 99399` (Luxembourg-Ville).
 * Comme l'usage le veut, les mètres sont tronqués, pas arrondis.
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
        require(zone in 1..60) { "Fuseau invalide : $zone" }
        require(easting in 0..99_999 && northing in 0..99_999) { "Chiffres hors du carré de 100 km" }
    }

    /** Carré de 100 km, ex. « 32UKV ». */
    val square100km: String get() = "$zone$band$column$row"

    fun format(digits: Int = 5): String {
        require(digits in 0..5)
        if (digits == 0) return "$zone$band $column$row"
        val div = pow10(5 - digits)
        val e = (easting / div).toString().padStart(digits, '0')
        val n = (northing / div).toString().padStart(digits, '0')
        return "$zone$band $column$row $e $n"
    }

    override fun toString() = format()

    fun toLatLon(): LatLon = UtmProjection.toLatLon(MgrsGrid.toUtm(this))

    companion object {
        private fun pow10(n: Int): Int = (1..n).fold(1) { acc, _ -> acc * 10 }

        fun from(p: LatLon): Mgrs = MgrsGrid.fromUtm(UtmProjection.toUtm(p), p.lat)

        /** Lit « 32UKV9281499399 » ou « 32U KV 92814 99399 » (précision de 0 à 5 chiffres). */
        fun parse(text: String): Mgrs {
            val s = text.replace(" ", "").uppercase()
            val m = Regex("^(\\d{1,2})([C-HJ-NP-X])([A-HJ-NP-Z])([A-HJ-NP-V])(\\d*)$").matchEntire(s)
                ?: throw IllegalArgumentException("Référence MGRS illisible : '$text'")
            val (zone, band, col, row, digits) = m.destructured
            require(digits.length % 2 == 0 && digits.length <= 10) { "Nombre de chiffres invalide : '$text'" }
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
        require(lat >= -80 && lat <= 84) { "MGRS hors UTM (latitude $lat) : UPS non géré" }
        return BANDS[floor(lat / 8 + 10).toInt().coerceIn(0, BANDS.length - 1)]
    }

    private fun bandBottomLat(band: Char): Double {
        val index = BANDS.indexOf(band)
        require(index >= 0) { "Bande invalide : $band" }
        return (index - 10) * 8.0
    }

    fun fromUtm(u: Utm, lat: Double): Mgrs {
        val col = floor(u.easting / 100_000).toInt()
        val row = floor(u.northing / 100_000).toInt() % 20
        val columnLetter = COLUMN_SETS[(u.zone - 1) % 3][col - 1]
        val rowLetter = ROW_SETS[(u.zone - 1) % 2][row]
        val e = floor(u.easting % 100_000).toInt()
        val n = floor(u.northing % 100_000).toInt()
        return Mgrs(u.zone, bandOf(lat), columnLetter, rowLetter, e, n)
    }

    fun toUtm(m: Mgrs): Utm {
        val north = m.band >= 'N'
        val col = COLUMN_SETS[(m.zone - 1) % 3].indexOf(m.column) + 1
        val row = ROW_SETS[(m.zone - 1) % 2].indexOf(m.row)
        require(col >= 1 && row >= 0) { "Carré de 100 km incohérent avec le fuseau : ${m.square100km}" }

        val easting = col * 100_000.0 + m.easting
        var northing = row * 100_000.0 + m.northing

        // Les lettres de ligne se répètent tous les 2 000 km : la bande de latitude lève l'ambiguïté.
        val bandLat = bandBottomLat(m.band)
        val zoneCentralLon = (m.zone - 1) * 6.0 - 180 + 3
        val bandNorthing = UtmProjection.toUtm(LatLon(bandLat, zoneCentralLon), m.zone).northing
        val bandFloor = floor(bandNorthing / 100_000) * 100_000
        while (northing < bandFloor) northing += 2_000_000
        return Utm(m.zone, north, easting, northing)
    }
}
