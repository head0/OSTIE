package ostie.core.search

/** What to look up in a names file: the full-text expression, and the house number if one was typed. */
data class NameQuery(
    val match: String,
    val houseNumber: String?,
)

/**
 * Places, streets and addresses of a region, searched by name (F-21). This is the part shared by
 * every platform: how a typed text becomes a lookup. Format: `docs/formats/names-file.md`.
 */
object Names {
    const val FORMAT = "ostie-names"
    const val VERSION = "1"

    // The same table as the tool that writes the file: both must cut a text into the same words.
    private val ACCENTS: Map<Char, String> =
        buildMap {
            fun all(
                letters: String,
                plain: String,
            ) = letters.forEach { put(it, plain) }
            all("àáâãäå", "a")
            all("èéêë", "e")
            all("ìíîï", "i")
            all("òóôõö", "o")
            all("ùúûü", "u")
            all("ýÿ", "y")
            all("ç", "c")
            all("ñ", "n")
            all("ß", "ss")
            all("œ", "oe")
            all("æ", "ae")
        }

    /** "Route de Peppange, à Bettembourg" → route, de, peppange, a, bettembourg. */
    fun words(text: String): List<String> {
        val plain =
            buildString {
                for (c in text.lowercase()) append(ACCENTS[c] ?: if (c in 'a'..'z' || c in '0'..'9') c else ' ')
            }
        return plain.split(' ').filter { it.isNotEmpty() }
    }

    /**
     * "31 route de peppange a bettembourg" → every word must start a word of the name (so a name
     * half typed is found), and 31 is the house number. `null` when there is nothing to look up.
     */
    fun query(text: String): NameQuery? {
        val all = words(text)
        // A number alone is not an address; one-letter words ("à", "l'") say nothing.
        val number = all.firstOrNull { it[0].isDigit() }.takeIf { all.size > 1 }
        val named = (if (number == null) all else all - number).filter { it.length > 1 }
        // Numbers alone are coordinates, not a name.
        if (named.none { it[0].isLetter() }) return null
        return NameQuery(named.joinToString(" ") { "$it*" }, number)
    }
}
