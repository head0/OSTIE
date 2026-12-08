package ostie.core

/**
 * The colours a drawn line or area can take (F-20). A short list of names rather than free RGB:
 * each platform draws a name with the shade that reads well on its map, and an export to another
 * tool maps a name to that tool's own colour. Format: `docs/formats/objects.md`.
 */
object Colours {
    const val RED = "red"
    const val ORANGE = "orange"
    const val YELLOW = "yellow"
    const val GREEN = "green"
    const val BLUE = "blue"
    const val PURPLE = "purple"
    const val BLACK = "black"
    const val WHITE = "white"

    val all: List<String> = listOf(RED, ORANGE, YELLOW, GREEN, BLUE, PURPLE, BLACK, WHITE)

    /** What an object without a colour, or with one this version does not know, is drawn in. */
    const val DEFAULT = RED

    fun from(code: String?): String = all.firstOrNull { it == code } ?: DEFAULT
}

/**
 * The reference to a point's photo (F-03): the SHA-256 of the JPEG file, 64 lowercase hex digits.
 * The journal never holds the image itself; the file is kept beside the session under that name.
 */
object PhotoRef {
    private const val HEX = "0123456789abcdef"

    /** Strict on purpose: the value becomes a file name, so nothing but hex digits may pass. */
    fun isValid(value: String): Boolean = value.length == 64 && value.all { it in HEX }
}
