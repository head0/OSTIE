package ostie.core.io

/**
 * JSON minimal, sans dépendance : objets dont les valeurs sont des chaînes, `null`
 * ou des objets du même genre. C'est tout ce dont le format de fichier a besoin,
 * et ça évite une bibliothèque de plus dans le cœur.
 */
internal object MiniJson {

    fun write(value: Map<String, Any?>): String = StringBuilder().also { writeObject(it, value) }.toString()

    private fun writeObject(out: StringBuilder, map: Map<String, Any?>) {
        out.append('{')
        var first = true
        for ((key, value) in map) {
            if (!first) out.append(',')
            first = false
            writeString(out, key)
            out.append(':')
            @Suppress("UNCHECKED_CAST")
            when (value) {
                null -> out.append("null")
                is String -> writeString(out, value)
                is Map<*, *> -> writeObject(out, value as Map<String, Any?>)
                else -> throw IllegalArgumentException("Type non géré : ${value::class}")
            }
        }
        out.append('}')
    }

    private fun writeString(out: StringBuilder, s: String) {
        out.append('"')
        for (c in s) {
            when (c) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> if (c < ' ') out.append("\\u%04x".format(c.code)) else out.append(c)
            }
        }
        out.append('"')
    }

    fun read(text: String): Map<String, Any?> {
        val parser = Parser(text)
        parser.skipSpaces()
        val result = parser.readObject()
        parser.skipSpaces()
        require(parser.atEnd()) { "Texte en trop après l'objet JSON" }
        return result
    }

    private class Parser(private val s: String) {
        private var i = 0

        fun atEnd() = i >= s.length

        fun skipSpaces() {
            while (i < s.length && s[i].isWhitespace()) i++
        }

        private fun expect(c: Char) {
            require(i < s.length && s[i] == c) { "Attendu '$c' en position $i" }
            i++
        }

        fun readObject(): Map<String, Any?> {
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipSpaces()
            if (i < s.length && s[i] == '}') {
                i++
                return map
            }
            while (true) {
                skipSpaces()
                val key = readString()
                skipSpaces()
                expect(':')
                skipSpaces()
                map[key] = readValue()
                skipSpaces()
                if (i < s.length && s[i] == ',') {
                    i++
                    continue
                }
                expect('}')
                return map
            }
        }

        private fun readValue(): Any? = when {
            s.startsWith("null", i) -> {
                i += 4
                null
            }
            i < s.length && s[i] == '"' -> readString()
            i < s.length && s[i] == '{' -> readObject()
            else -> throw IllegalArgumentException("Valeur inattendue en position $i")
        }

        private fun readString(): String {
            expect('"')
            val out = StringBuilder()
            while (true) {
                require(i < s.length) { "Chaîne non terminée" }
                val c = s[i++]
                when (c) {
                    '"' -> return out.toString()
                    '\\' -> {
                        require(i < s.length) { "Échappement incomplet" }
                        when (val e = s[i++]) {
                            '"' -> out.append('"')
                            '\\' -> out.append('\\')
                            '/' -> out.append('/')
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')
                            'b' -> out.append('\b')
                            'f' -> out.append('\u000c')
                            'u' -> {
                                require(i + 4 <= s.length) { "Échappement \\u incomplet" }
                                out.append(s.substring(i, i + 4).toInt(16).toChar())
                                i += 4
                            }
                            else -> throw IllegalArgumentException("Échappement inconnu : \\$e")
                        }
                    }
                    else -> out.append(c)
                }
            }
        }
    }
}
