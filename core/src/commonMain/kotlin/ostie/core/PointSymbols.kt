package ostie.core

/**
 * The symbol of a point (F-03, D-14). `sidc` is its MIL-STD-2525C code, the one TAK tools read:
 * an ATAK user receiving the point will see the same symbol (D-15).
 */
data class PointSymbol(
    val id: String,
    val sidc: String? = null,
)

/**
 * The short set of symbols a point can carry: everyday ones, NATO unit frames, and the user's own
 * (an emoji or a few letters, kept in the point's `glyph` field).
 */
object PointSymbols {
    /** A plain dot: what a point is when it carries no symbol. */
    const val POINT = "point"

    /** The user's own symbol: the point's `glyph` field holds what to draw. */
    const val CUSTOM = "custom"

    // shortcut: the everyday symbols have no 2525 code yet; map them when the CoT export arrives (D-15).
    val simple: List<PointSymbol> =
        listOf(POINT, "danger", "rally", "resource", "vehicle", "person", "water", "medical", "observation")
            .map { PointSymbol(it) }

    /** Affiliation and its letter in the code: the shape and colour of the frame. */
    val affiliations: List<Pair<String, Char>> =
        listOf("friend" to 'F', "hostile" to 'H', "neutral" to 'N', "unknown" to 'U')

    /** What the unit is and its function code: the drawing inside the frame. */
    val functions: List<Pair<String, String>> =
        listOf("unit" to "U-----", "infantry" to "UCI---", "armour" to "UCA---", "medical" to "USM---")

    /** Ground units, present: `nato.<affiliation>.<function>`. */
    val nato: List<PointSymbol> =
        affiliations.flatMap { (affiliation, letter) ->
            functions.map { (function, code) -> PointSymbol("nato.$affiliation.$function", "S${letter}GP$code-----") }
        }

    val all: List<PointSymbol> = simple + nato

    /** `null` for an id this version does not know: the point is then shown as a plain dot. */
    fun find(id: String?): PointSymbol? = all.firstOrNull { it.id == id }
}
