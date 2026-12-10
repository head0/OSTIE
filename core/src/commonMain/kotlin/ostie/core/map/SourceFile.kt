package ostie.core.map

/**
 * A map source file of Mobile Atlas Creator or ATAK (`customMapSource`, C7a, D-54, ADR 0005): a
 * name, zooms and a tile address with `{$z}`, `{$x}` and `{$y}`. The file comes from outside, so
 * it is read by hand and not by an XML library: a DOCTYPE or an entity declaration is refused
 * outright, and nothing the file names is ever fetched or opened.
 */
object SourceFile {
    /** A source file is a few hundred bytes; past this it is something else. */
    const val MAX_BYTES = 64 * 1024

    /** Longer names are cut: they show on one line of the Maps screen. */
    const val MAX_NAME = 60

    enum class Problem { TOO_LARGE, FORBIDDEN, NOT_A_SOURCE, NO_NAME, NO_ADDRESS, BAD_ADDRESS, BAD_ZOOMS }

    sealed interface Result {
        data class Good(
            val source: TileSource,
        ) : Result

        data class Bad(
            val problem: Problem,
        ) : Result
    }

    /** Whether a file opened with OSTIE is text starting with a tag, and so not a map (C7a). */
    fun looksLikeXml(start: ByteArray): Boolean =
        start
            .decodeToString()
            .removePrefix(BOM)
            .trimStart()
            .startsWith("<")

    fun read(bytes: ByteArray): Result {
        if (bytes.size > MAX_BYTES) return Result.Bad(Problem.TOO_LARGE)
        val text = bytes.decodeToString().removePrefix(BOM)
        if (DECLARATION.containsMatchIn(text)) return Result.Bad(Problem.FORBIDDEN)
        val body = text.replace(PROLOG_OR_COMMENT, "").trim()
        val inner = ROOT.matchEntire(body)?.groupValues?.get(1) ?: return Result.Bad(Problem.NOT_A_SOURCE)
        val fields = HashMap<String, String>()
        for (tag in TAGS) {
            val raw = Regex("<$tag(?:\\s[^>]*)?>([\\s\\S]*?)</$tag>").find(inner)?.groupValues?.get(1) ?: continue
            fields[tag] = value(raw) ?: return Result.Bad(Problem.NOT_A_SOURCE)
        }
        val name =
            fields["name"]
                .orEmpty()
                .filterNot { it.isISOControl() }
                .trim()
                .take(MAX_NAME)
                .trim()
        if (name.isEmpty()) return Result.Bad(Problem.NO_NAME)
        val url = fields["url"].orEmpty().trim()
        if (url.isEmpty()) return Result.Bad(Problem.NO_ADDRESS)
        val template = template(url, fields["serverParts"]) ?: return Result.Bad(Problem.BAD_ADDRESS)
        if (fields["invertYCoordinate"]?.trim().equals(
                "true",
                ignoreCase = true,
            )
        ) {
            return Result.Bad(Problem.BAD_ADDRESS)
        }
        val system = fields["coordinateSystem"]?.trim()
        if (!system.isNullOrEmpty() && system != "EPSG:3857") return Result.Bad(Problem.BAD_ADDRESS)
        val min = fields["minZoom"]?.trim()?.toIntOrNull()
        val max = fields["maxZoom"]?.trim()?.toIntOrNull()
        if (min == null || max == null || min < 0 || max > TileSource.MAX_ZOOM || min > max) {
            return Result.Bad(Problem.BAD_ZOOMS)
        }
        val source = TileSource(name, template, min, max)
        return if (source.isValid) Result.Good(source) else Result.Bad(Problem.BAD_ADDRESS)
    }

    /** The text of an element, with XML's own escapes undone; `null` when it holds more than text. */
    private fun value(raw: String): String? {
        CDATA.matchEntire(raw.trim())?.let { return it.groupValues[1] }
        // A tag inside, or an & that starts no escape: not the plain text of a source file.
        if ('<' in raw || '&' in ESCAPE.replace(raw, "")) return null
        var unknown = false
        val text =
            ESCAPE.replace(raw) { m ->
                val code = m.groupValues[1]
                when {
                    code == "amp" -> "&"
                    code == "lt" -> "<"
                    code == "gt" -> ">"
                    code == "quot" -> "\""
                    code == "apos" -> "'"
                    code.startsWith("#x") -> code.drop(2).toIntOrNull(16)?.let(::character)
                    code.startsWith("#") -> code.drop(1).toIntOrNull()?.let(::character)
                    else -> null
                } ?: "".also { unknown = true }
            }
        return if (unknown) null else text
    }

    // Only the plain range: enough for names and addresses, and nothing strange to show.
    private fun character(code: Int): String? = if (code in 0x20..0xFFFF) code.toChar().toString() else null

    /** The address in OSTIE's form, asked over https; `null` if OSTIE cannot follow it. */
    private fun template(
        url: String,
        serverParts: String?,
    ): String? {
        if (url.any { it.isWhitespace() }) return null
        val separator = url.indexOf("://")
        if (separator < 0) return null
        // OSTIE asks for tiles only over https (F-24); most servers of an http address answer both.
        if (url.substring(0, separator).lowercase() !in setOf("http", "https")) return null
        var template = "https" + url.substring(separator)
        if ("{\$serverpart}" in template) {
            val part = serverParts?.trim()?.split(Regex("\\s+"))?.firstOrNull { it.isNotEmpty() } ?: return null
            template = template.replace("{\$serverpart}", part)
        }
        template = template.replace("{\$z}", "{z}").replace("{\$x}", "{x}").replace("{\$y}", "{y}")
        // Anything else in braces ({$q}, {$invY}...) is a way of numbering tiles OSTIE does not use.
        return if ("{\$" in template) null else template
    }

    private val BOM = Char(0xFEFF).toString()
    private val TAGS =
        listOf("name", "minZoom", "maxZoom", "url", "serverParts", "invertYCoordinate", "coordinateSystem")
    private val DECLARATION = Regex("<!(DOCTYPE|ENTITY)", RegexOption.IGNORE_CASE)
    private val PROLOG_OR_COMMENT = Regex("<\\?[\\s\\S]*?\\?>|<!--[\\s\\S]*?-->")
    private val ROOT = Regex("<customMapSource(?:\\s[^>]*)?>([\\s\\S]*)</customMapSource>")
    private val CDATA = Regex("<!\\[CDATA\\[([\\s\\S]*?)]]>")
    private val ESCAPE = Regex("&(#x[0-9a-fA-F]{1,6}|#[0-9]{1,7}|[A-Za-z]+);")
}
