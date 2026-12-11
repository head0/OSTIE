package ostie.core.paste

/** What one paste gives (ADR 0006). */
sealed interface PasteResult {
    /** Every piece is there: the elements that can be drawn, and how many could not. */
    data class Complete(
        val elements: List<PasteElement>,
        val unreadable: Int,
    ) : PasteResult

    /** Some pieces are still needed: numbered from 1, out of [pieces]. */
    data class Waiting(
        val pieces: Int,
        val missing: List<Int>,
        val damaged: List<Int>,
    ) : PasteResult

    /** Every piece passed its check but the whole text did not: ask for it again. */
    data object Damaged : PasteResult

    /** `OST2` or later: made by a newer OSTIE. */
    data object NewerVersion : PasteResult

    /** Nothing in the pasted text looks like a piece. */
    data object NothingFound : PasteResult
}

/**
 * The lenient reader of ADR 0006. It keeps the pieces it has between pastes, so the pieces of one
 * text can be pasted one by one, in any order, or all at once with words around them.
 */
class PasteReader {
    private class Partial(
        val n: Int,
    ) {
        val pieces = mutableMapOf<Int, String>()
        val damaged = mutableSetOf<Int>()
    }

    private val texts = mutableMapOf<String, Partial>()

    fun paste(text: String): PasteResult {
        val matches = PIECE.findAll(text).toList()
        if (matches.isEmpty()) return PasteResult.NothingFound
        val ours = matches.filter { it.groupValues[1] == "1" }
        if (ours.isEmpty()) return PasteResult.NewerVersion

        val touched = mutableListOf<Pair<String, Boolean>>()
        for (m in ours) {
            val k = m.groupValues[2].toInt()
            val n = m.groupValues[3].toInt()
            if (n !in 1..PasteFormat.MAX_PIECES || k !in 1..n) continue
            val id = normalise(m.groupValues[4])
            val symbols = normalise(m.groupValues[5])
            val data = symbols.dropLast(4)
            val ok =
                symbols.length > 4 &&
                    symbols.all { it in PasteFormat.ALPHABET } &&
                    PasteFormat.pieceCheck(k, n, id, data) == symbols.takeLast(4)
            val partial = texts.getOrPut(id) { Partial(n) }
            if (partial.n != n) continue
            if (ok) {
                partial.pieces[k] = data
                partial.damaged -= k
            } else if (k !in partial.pieces) {
                partial.damaged += k
            }
            touched += id to ok
        }
        // The text this paste was about: one now complete, or else the last one a good piece reached.
        val id =
            touched.map { it.first }.lastOrNull { texts.getValue(it).pieces.size == texts.getValue(it).n }
                ?: touched.lastOrNull { it.second }?.first
                ?: touched.lastOrNull()?.first
                ?: return PasteResult.NothingFound
        val partial = texts.getValue(id)
        if (partial.pieces.size < partial.n) {
            val missing = (1..partial.n).filter { it !in partial.pieces && it !in partial.damaged }
            return PasteResult.Waiting(partial.n, missing, partial.damaged.sorted())
        }
        texts.remove(id)
        val payload =
            (1..partial.n).fold(ByteArray(0)) { acc, k -> acc + PasteFormat.unbase32(partial.pieces.getValue(k)) }
        if (PasteFormat.textId(payload) != id) return PasteResult.Damaged
        return runCatching { PasteFormat.decode(payload) }
            .map { PasteResult.Complete(it.elements, it.unreadable) }
            .getOrDefault(PasteResult.Damaged)
    }

    private companion object {
        val PIECE =
            Regex(
                """\bOST(\d+)\s+(\d{1,2})\s*/\s*(\d{1,2})\s+([0-9A-Z]{4})\s+([0-9A-Z \t\r\n-]+?)\s*\.""",
                RegexOption.IGNORE_CASE,
            )

        /** What a hand copy may change: small letters, spaces and dashes, `O` for 0, `I` or `L` for 1. */
        fun normalise(text: String): String =
            text
                .filterNot { it.isWhitespace() || it == '-' }
                .uppercase()
                .replace('O', '0')
                .replace('I', '1')
                .replace('L', '1')
    }
}
