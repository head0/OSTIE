package ostie.core.grid

import kotlin.math.floor

/**
 * Short reference of the OSTIE grid (F-15): the MGRS 1 km square, plus a sub-square
 * numbered like a keypad, Squad style. Only a display layer on top of MGRS (D-10).
 *
 * `47 12` = the 1 km square whose MGRS easting starts with 47 and northing with 12.
 * `47 12-7` = its top-left 333 m sub-square.
 *
 * It is MGRS with the beginning left out: the conversion is exact as long as we know which
 * 100 km square we are in. When that is not certain, the full reference is shown
 * (see [GridDisplay] and [ShortRefResolver]).
 */
data class ShortRef(
    val kmEasting: Int,
    val kmNorthing: Int,
    val key: Int? = null,
) {
    init {
        require(kmEasting in 0..99 && kmNorthing in 0..99) { "Invalid 1 km square" }
        require(key == null || key in 1..9) { "Invalid sub-square: $key" }
    }

    fun format(): String = "${twoDigits(kmEasting)} ${twoDigits(kmNorthing)}" + (key?.let { "-$it" } ?: "")

    override fun toString() = format()

    companion object {
        fun of(
            m: Mgrs,
            withKey: Boolean = true,
        ): ShortRef =
            ShortRef(
                kmEasting = m.easting / 1000,
                kmNorthing = m.northing / 1000,
                key = if (withKey) Keypad.keyOf(m.easting % 1000, m.northing % 1000) else null,
            )

        /** Reads "47 12", "4712", "47 12-7" or "47 12 7". */
        fun parse(text: String): ShortRef {
            val m =
                Regex("^\\s*(\\d{2})\\s*(\\d{2})(?:\\s*[- ]\\s*([1-9]))?\\s*$").matchEntire(text)
                    ?: throw IllegalArgumentException("Unreadable short reference: '$text'")
            val (e, n, k) = m.destructured
            return ShortRef(e.toInt(), n.toInt(), k.takeIf { it.isNotEmpty() }?.toInt())
        }
    }
}

/**
 * The 333 m sub-squares of a 1 km square, numbered like a keypad:
 * ```
 * 7 8 9
 * 4 5 6
 * 1 2 3
 * ```
 */
object Keypad {
    private const val CELL = 1000.0 / 3

    fun keyOf(
        metersEast: Int,
        metersNorth: Int,
    ): Int {
        require(metersEast in 0..999 && metersNorth in 0..999)
        val col = floor(metersEast / CELL).toInt().coerceAtMost(2)
        val row = floor(metersNorth / CELL).toInt().coerceAtMost(2)
        return row * 3 + col + 1
    }

    /** Centre of the sub-square, in metres from the south-west corner of the 1 km square. */
    fun center(key: Int): Pair<Double, Double> {
        require(key in 1..9)
        val col = (key - 1) % 3
        val row = (key - 1) / 3
        return (col + 0.5) * CELL to (row + 0.5) * CELL
    }
}

/** One possible position for a short reference. */
data class Candidate(
    val mgrs: Mgrs,
    val position: LatLon,
    val distanceMeters: Double,
)

object ShortRefResolver {
    /**
     * Every position `ref` can designate within `radiusMeters` of `near` (my position, or
     * the centre of the map). More than one result = ambiguous: the full reference is
     * needed. The typical case is the boundary between two UTM zones, such as the 6° E
     * meridian that crosses Luxembourg.
     */
    fun candidates(
        ref: ShortRef,
        near: LatLon,
        radiusMeters: Double = 50_000.0,
    ): List<Candidate> {
        val (offsetE, offsetN) = ref.key?.let(Keypad::center) ?: (500.0 to 500.0)
        val half = if (ref.key == null) 500.0 else 1000.0 / 6
        val home = UtmProjection.zoneOf(near)
        val found = LinkedHashMap<String, Candidate>()

        for (zone in (home - 1)..(home + 1)) {
            if (zone !in 1..60) continue
            val u = UtmProjection.toUtm(near, zone)
            val col0 = floor(u.easting / 100_000).toInt()
            val row0 = floor(u.northing / 100_000).toInt()
            for (dc in -1..1) {
                for (dr in -1..1) {
                    val col = col0 + dc
                    val row = row0 + dr
                    if (col !in 1..8 || row < 0) continue
                    val easting = col * 100_000.0 + ref.kmEasting * 1000 + offsetE
                    val northing = row * 100_000.0 + ref.kmNorthing * 1000 + offsetN
                    val p =
                        runCatching { UtmProjection.toLatLon(Utm(zone, u.north, easting, northing)) }.getOrNull()
                            ?: continue
                    if (p.lat < -80 || p.lat > 84) continue
                    // A square only exists in the grid of its own zone: keep it if at least one part
                    // (centre or corner) falls in that zone, so a square cut by the zone boundary
                    // is still found.
                    val corners = listOf(-half to -half, half to -half, -half to half, half to half, 0.0 to 0.0)
                    val inZone =
                        corners.any { (de, dn) ->
                            runCatching { UtmProjection.toLatLon(Utm(zone, u.north, easting + de, northing + dn)) }
                                .getOrNull()
                                ?.let { UtmProjection.zoneOf(it) == zone } ?: false
                        }
                    if (!inZone) continue
                    val d = UtmProjection.distanceMeters(near, p)
                    if (d > radiusMeters) continue
                    val m = MgrsGrid.fromUtm(Utm(zone, u.north, easting, northing), p.lat)
                    val key = m.format()
                    if (key !in found) found[key] = Candidate(m, p, d)
                }
            }
        }
        return found.values.sortedBy { it.distanceMeters }
    }

    /** The designated position if it is unique within the radius, otherwise `null` (ambiguous or not found). */
    fun resolve(
        ref: ShortRef,
        near: LatLon,
        radiusMeters: Double = 50_000.0,
    ): Candidate? = candidates(ref, near, radiusMeters).singleOrNull()
}

/** Grid display rules by zoom level (F-15). */
object GridDisplay {
    enum class Level {
        /** Wide view: full MGRS, lines every 10 km. */
        FULL_MGRS,

        /** Medium view: 1 km squares, short reference "47 12". */
        KM_SQUARES,

        /** Close view: sub-squares 1 to 9, "47 12-7". */
        KEYPAD,
    }

    fun levelFor(visibleWidthMeters: Double): Level =
        when {
            visibleWidthMeters > 20_000 -> Level.FULL_MGRS
            visibleWidthMeters > 2_500 -> Level.KM_SQUARES
            else -> Level.KEYPAD
        }

    /**
     * True if the visible area touches more than one 100 km square (so possibly more than one
     * zone): a short reference would be ambiguous there, so the full reference is shown.
     * `points` = the corners and the centre of the screen.
     */
    fun needsFullReference(points: List<LatLon>): Boolean = points.map { Mgrs.from(it).square100km }.toSet().size > 1
}

private fun twoDigits(n: Int): String = n.toString().padStart(2, '0')
