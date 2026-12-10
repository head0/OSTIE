package ostie.app

import java.io.File

/** The text of a string resource as written in `values` (English) or `values-fr`, for the tests. */
internal fun textOf(
    id: Int,
    dir: String = "values",
): String? {
    val name =
        R.string::class.java.fields
            .first { it.getInt(null) == id }
            .name
    val xml = File("src/main/res/$dir/strings.xml").readText()
    return Regex("""<string name="$name">([^<]*)""")
        .find(xml)
        ?.groupValues
        ?.get(1)
        ?.replace("\'", "'")
}
