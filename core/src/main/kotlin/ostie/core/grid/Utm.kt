package ostie.core.grid

import kotlin.math.abs
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.atanh
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan

/** Position WGS84 en degrés décimaux. */
data class LatLon(val lat: Double, val lon: Double) {
    init {
        require(lat in -90.0..90.0) { "Latitude hors bornes : $lat" }
        require(lon in -180.0..180.0) { "Longitude hors bornes : $lon" }
    }
}

/** Coordonnées UTM. `northing` inclut le faux nord de 10 000 km dans l'hémisphère sud. */
data class Utm(val zone: Int, val north: Boolean, val easting: Double, val northing: Double)

/**
 * Projection UTM sur l'ellipsoïde WGS84, par les séries de Krüger à l'ordre n⁶
 * (précision millimétrique dans la zone). Couvre les latitudes −80° à 84° ;
 * au-delà, MGRS passe en UPS, non géré ici.
 */
object UtmProjection {
    private const val A = 6378137.0
    private const val F = 1 / 298.257223563
    private const val K0 = 0.9996
    private const val FALSE_EASTING = 500_000.0
    private const val FALSE_NORTHING = 10_000_000.0

    private val E = sqrt(F * (2 - F))
    private val N = F / (2 - F)
    private val N2 = N * N
    private val N3 = N2 * N
    private val N4 = N3 * N
    private val N5 = N4 * N
    private val N6 = N5 * N
    private val RECTIFYING_A = A / (1 + N) * (1 + N2 / 4 + N4 / 64 + N6 / 256)

    private val ALPHA = doubleArrayOf(
        N / 2 - 2.0 / 3 * N2 + 5.0 / 16 * N3 + 41.0 / 180 * N4 - 127.0 / 288 * N5 + 7891.0 / 37800 * N6,
        13.0 / 48 * N2 - 3.0 / 5 * N3 + 557.0 / 1440 * N4 + 281.0 / 630 * N5 - 1983433.0 / 1935360 * N6,
        61.0 / 240 * N3 - 103.0 / 140 * N4 + 15061.0 / 26880 * N5 + 167603.0 / 181440 * N6,
        49561.0 / 161280 * N4 - 179.0 / 168 * N5 + 6601661.0 / 7257600 * N6,
        34729.0 / 80640 * N5 - 3418889.0 / 1995840 * N6,
        212378941.0 / 319334400 * N6,
    )

    private val BETA = doubleArrayOf(
        N / 2 - 2.0 / 3 * N2 + 37.0 / 96 * N3 - 1.0 / 360 * N4 - 81.0 / 512 * N5 + 96199.0 / 604800 * N6,
        1.0 / 48 * N2 + 1.0 / 15 * N3 - 437.0 / 1440 * N4 + 46.0 / 105 * N5 - 1118711.0 / 3870720 * N6,
        17.0 / 480 * N3 - 37.0 / 840 * N4 - 209.0 / 4480 * N5 + 5569.0 / 90720 * N6,
        4397.0 / 161280 * N4 - 11.0 / 504 * N5 - 830251.0 / 7257600 * N6,
        4583.0 / 161280 * N5 - 108847.0 / 3991680 * N6,
        20648693.0 / 638668800 * N6,
    )

    /**
     * Fuseau UTM d'une position, exceptions de la Norvège (32V) et du Svalbard (31X à 37X) comprises.
     */
    fun zoneOf(p: LatLon): Int {
        var zone = floor((p.lon + 180) / 6).toInt() + 1
        if (zone > 60) zone = 60
        if (p.lat >= 56 && p.lat < 64 && p.lon >= 3 && p.lon < 12) zone = 32
        if (p.lat >= 72 && p.lat <= 84 && p.lon >= 0) {
            zone = when {
                p.lon < 9 -> 31
                p.lon < 21 -> 33
                p.lon < 33 -> 35
                p.lon < 42 -> 37
                else -> zone
            }
        }
        return zone
    }

    private fun centralMeridianRad(zone: Int): Double = Math.toRadians((zone - 1) * 6.0 - 180 + 3)

    /** Projette dans le fuseau naturel de la position, ou dans `forcedZone` (fuseau voisin). */
    fun toUtm(p: LatLon, forcedZone: Int? = null): Utm {
        val zone = forcedZone ?: zoneOf(p)
        val phi = Math.toRadians(p.lat)
        val lambda = Math.toRadians(p.lon) - centralMeridianRad(zone)

        val tau = tan(phi)
        val sigma = sinh(E * atanh(E * tau / sqrt(1 + tau * tau)))
        val tauP = tau * sqrt(1 + sigma * sigma) - sigma * sqrt(1 + tau * tau)

        val xiP = atan2(tauP, cos(lambda))
        val etaP = asinh(sin(lambda) / sqrt(tauP * tauP + cos(lambda) * cos(lambda)))

        var xi = xiP
        var eta = etaP
        for (j in 1..6) {
            val a = ALPHA[j - 1]
            xi += a * sin(2 * j * xiP) * cosh(2 * j * etaP)
            eta += a * cos(2 * j * xiP) * sinh(2 * j * etaP)
        }

        val easting = K0 * RECTIFYING_A * eta + FALSE_EASTING
        var northing = K0 * RECTIFYING_A * xi
        val north = p.lat >= 0
        if (!north) northing += FALSE_NORTHING
        return Utm(zone, north, easting, northing)
    }

    fun toLatLon(u: Utm): LatLon {
        val x = u.easting - FALSE_EASTING
        val y = if (u.north) u.northing else u.northing - FALSE_NORTHING

        val eta = x / (K0 * RECTIFYING_A)
        val xi = y / (K0 * RECTIFYING_A)

        var xiP = xi
        var etaP = eta
        for (j in 1..6) {
            val b = BETA[j - 1]
            xiP -= b * sin(2 * j * xi) * cosh(2 * j * eta)
            etaP -= b * cos(2 * j * xi) * sinh(2 * j * eta)
        }

        val sinhEtaP = sinh(etaP)
        val sinXiP = sin(xiP)
        val cosXiP = cos(xiP)
        val tauP = sinXiP / sqrt(sinhEtaP * sinhEtaP + cosXiP * cosXiP)

        var tau = tauP
        for (iteration in 0 until 10) {
            val sigma = sinh(E * atanh(E * tau / sqrt(1 + tau * tau)))
            val tauI = tau * sqrt(1 + sigma * sigma) - sigma * sqrt(1 + tau * tau)
            val delta = (tauP - tauI) / sqrt(1 + tauI * tauI) *
                (1 + (1 - E * E) * tau * tau) / ((1 - E * E) * sqrt(1 + tau * tau))
            tau += delta
            if (abs(delta) < 1e-12) break
        }

        val phi = atan(tau)
        val lambda = atan2(sinhEtaP, cosXiP) + centralMeridianRad(u.zone)
        var lon = Math.toDegrees(lambda)
        if (lon > 180) lon -= 360
        if (lon < -180) lon += 360
        return LatLon(Math.toDegrees(phi), lon)
    }

    /** Distance au sol (formule de haversine, sphère moyenne), en mètres. */
    fun distanceMeters(a: LatLon, b: LatLon): Double {
        val r = 6_371_008.8
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * atan2(sqrt(h), sqrt(1 - h))
    }
}
