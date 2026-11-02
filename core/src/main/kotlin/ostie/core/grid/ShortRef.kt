package ostie.core.grid

import kotlin.math.floor

/**
 * Référence courte du carroyage OSTIE (exigence F-15) : le carré de 1 km du MGRS,
 * plus un sous-carré numéroté comme un pavé numérique, façon Squad.
 *
 * `47 12` = le carré de 1 km dont l'abscisse MGRS commence par 47 et l'ordonnée par 12.
 * `47 12-7` = son sous-carré de 333 m en haut à gauche.
 *
 * C'est du MGRS dont on n'écrit pas le début : la conversion est exacte tant que l'on sait
 * dans quel carré de 100 km on se trouve. Quand ce n'est pas certain, on affiche la référence
 * complète (voir [GridDisplay] et [ShortRefResolver]).
 */
data class ShortRef(val kmEasting: Int, val kmNorthing: Int, val key: Int? = null) {
    init {
        require(kmEasting in 0..99 && kmNorthing in 0..99) { "Carré de 1 km invalide" }
        require(key == null || key in 1..9) { "Sous-carré invalide : $key" }
    }

    fun format(): String = "%02d %02d".format(kmEasting, kmNorthing) + (key?.let { "-$it" } ?: "")

    override fun toString() = format()

    companion object {
        fun of(m: Mgrs, withKey: Boolean = true): ShortRef = ShortRef(
            kmEasting = m.easting / 1000,
            kmNorthing = m.northing / 1000,
            key = if (withKey) Keypad.keyOf(m.easting % 1000, m.northing % 1000) else null,
        )

        /** Lit « 47 12 », « 4712 », « 47 12-7 » ou « 47 12 7 ». */
        fun parse(text: String): ShortRef {
            val m = Regex("^\\s*(\\d{2})\\s*(\\d{2})(?:\\s*[- ]\\s*([1-9]))?\\s*$").matchEntire(text)
                ?: throw IllegalArgumentException("Référence courte illisible : '$text'")
            val (e, n, k) = m.destructured
            return ShortRef(e.toInt(), n.toInt(), k.takeIf { it.isNotEmpty() }?.toInt())
        }
    }
}

/**
 * Sous-carrés de 333 m d'un carré de 1 km, numérotés comme un pavé numérique :
 * ```
 * 7 8 9
 * 4 5 6
 * 1 2 3
 * ```
 */
object Keypad {
    private const val CELL = 1000.0 / 3

    fun keyOf(metersEast: Int, metersNorth: Int): Int {
        require(metersEast in 0..999 && metersNorth in 0..999)
        val col = floor(metersEast / CELL).toInt().coerceAtMost(2)
        val row = floor(metersNorth / CELL).toInt().coerceAtMost(2)
        return row * 3 + col + 1
    }

    /** Centre du sous-carré, en mètres depuis le coin sud-ouest du carré de 1 km. */
    fun center(key: Int): Pair<Double, Double> {
        require(key in 1..9)
        val col = (key - 1) % 3
        val row = (key - 1) / 3
        return (col + 0.5) * CELL to (row + 0.5) * CELL
    }
}

/** Une position possible pour une référence courte. */
data class Candidate(val mgrs: Mgrs, val position: LatLon, val distanceMeters: Double)

object ShortRefResolver {
    /**
     * Toutes les positions que peut désigner `ref` à moins de `radiusMeters` de `near`
     * (ma position, ou le centre de la carte). Plus d'un résultat = ambigu : il faut la
     * référence complète. Le cas typique est la limite entre deux fuseaux UTM, comme le
     * méridien 6° E qui coupe le Luxembourg.
     */
    fun candidates(ref: ShortRef, near: LatLon, radiusMeters: Double = 50_000.0): List<Candidate> {
        val (offsetE, offsetN) = ref.key?.let(Keypad::center) ?: (500.0 to 500.0)
        val half = if (ref.key == null) 500.0 else 1000.0 / 6
        val home = UtmProjection.zoneOf(near)
        val found = LinkedHashMap<String, Candidate>()

        for (zone in (home - 1)..(home + 1)) {
            if (zone !in 1..60) continue
            val u = UtmProjection.toUtm(near, zone)
            val col0 = floor(u.easting / 100_000).toInt()
            val row0 = floor(u.northing / 100_000).toInt()
            for (dc in -1..1) for (dr in -1..1) {
                val col = col0 + dc
                val row = row0 + dr
                if (col !in 1..8 || row < 0) continue
                val easting = col * 100_000.0 + ref.kmEasting * 1000 + offsetE
                val northing = row * 100_000.0 + ref.kmNorthing * 1000 + offsetN
                val p = runCatching { UtmProjection.toLatLon(Utm(zone, u.north, easting, northing)) }.getOrNull()
                    ?: continue
                if (p.lat < -80 || p.lat > 84) continue
                // Une case n'existe que dans le carroyage de son propre fuseau : on la garde si
                // une partie au moins (centre ou coin) tombe dans ce fuseau. Une case coupée par
                // la limite des fuseaux est donc bien trouvée.
                val corners = listOf(-half to -half, half to -half, -half to half, half to half, 0.0 to 0.0)
                val inZone = corners.any { (de, dn) ->
                    runCatching { UtmProjection.toLatLon(Utm(zone, u.north, easting + de, northing + dn)) }
                        .getOrNull()?.let { UtmProjection.zoneOf(it) == zone } ?: false
                }
                if (!inZone) continue
                val d = UtmProjection.distanceMeters(near, p)
                if (d > radiusMeters) continue
                val m = MgrsGrid.fromUtm(Utm(zone, u.north, easting, northing), p.lat)
                found.putIfAbsent(m.format(), Candidate(m, p, d))
            }
        }
        return found.values.sortedBy { it.distanceMeters }
    }

    /** La position désignée si elle est unique dans le rayon, sinon `null` (ambigu ou introuvable). */
    fun resolve(ref: ShortRef, near: LatLon, radiusMeters: Double = 50_000.0): Candidate? =
        candidates(ref, near, radiusMeters).singleOrNull()
}

/** Règles d'affichage du carroyage selon le zoom (exigence F-15). */
object GridDisplay {
    enum class Level {
        /** Vue large : MGRS complet, lignes tous les 10 km. */
        FULL_MGRS,

        /** Vue moyenne : carrés de 1 km, référence courte « 47 12 ». */
        KM_SQUARES,

        /** Vue proche : sous-carrés 1 à 9, « 47 12-7 ». */
        KEYPAD,
    }

    fun levelFor(visibleWidthMeters: Double): Level = when {
        visibleWidthMeters > 20_000 -> Level.FULL_MGRS
        visibleWidthMeters > 2_500 -> Level.KM_SQUARES
        else -> Level.KEYPAD
    }

    /**
     * Vrai si la zone visible touche plus d'un carré de 100 km (donc éventuellement plus d'un
     * fuseau) : une référence courte y serait ambiguë, on affiche la référence complète.
     * `points` = les coins et le centre de l'écran.
     */
    fun needsFullReference(points: List<LatLon>): Boolean =
        points.map { Mgrs.from(it).square100km }.toSet().size > 1
}
