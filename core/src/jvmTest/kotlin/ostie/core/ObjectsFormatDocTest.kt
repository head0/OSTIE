package ostie.core

import java.io.File
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * `docs/formats/objects.md` is the reference for what an object holds. This test fails as soon as
 * a field, kind, visibility, colour or symbol exists in the code without a row in that page.
 */
class ObjectsFormatDocTest {
    private val page: String = findPage().readText()

    /** The first cell of every table row of the page that is a single code span: `| `kind` | … |`. */
    private val documented: Set<String> =
        Regex("""^\|\s*`([^`]+)`\s*\|""", RegexOption.MULTILINE).findAll(page).map { it.groupValues[1] }.toSet()

    /** Gradle runs tests from the module's folder; the page is in the repository's `docs/`. */
    private fun findPage(): File {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(dir, "docs/formats/objects.md")
            if (candidate.isFile) return candidate
            dir = dir.parentFile
        }
        fail("docs/formats/objects.md not found above ${File("").absolutePath}")
    }

    /** Every `const val` of text declared in a Kotlin `object`, found without naming them one by one. */
    private fun constantsOf(holder: Any): List<String> =
        holder.javaClass.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .map {
                it.isAccessible = true
                it.get(null) as String
            }

    private fun assertDocumented(
        what: String,
        values: List<String>,
    ) {
        assertTrue(values.isNotEmpty(), "No $what found in the code: the test no longer looks at the right place")
        val missing = values.filter { it !in documented }
        assertTrue(missing.isEmpty(), "$what missing from docs/formats/objects.md (one table row each): $missing")
    }

    @Test
    fun everyFieldNameIsDocumented() {
        assertDocumented("Field names", constantsOf(Fields) + "${LinePath.PREFIX}<n>")
    }

    @Test
    fun everyKindIsDocumented() {
        assertDocumented("Kinds", constantsOf(Kinds))
    }

    @Test
    fun everyVisibilityIsDocumented() {
        assertDocumented("Visibility codes", Visibility.entries.map { it.code })
    }

    @Test
    fun everySymbolIsDocumented() {
        assertDocumented("Symbol ids", PointSymbols.all.map { it.id } + constantsOf(PointSymbols))
    }

    @Test
    fun everyNatoCodeIsDocumented() {
        for (symbol in PointSymbols.nato) {
            assertTrue(page.contains("| `${symbol.id}` | `${symbol.sidc}` |"), "2525C code of ${symbol.id}")
        }
    }

    @Test
    fun everyColourIsDocumented() {
        assertDocumented("Colours", Colours.all + constantsOf(Colours))
    }

    @Test
    fun theReflectionSeesTheConstants() {
        // Guards the test itself: if the compiler stopped exposing constants this way, it would pass on nothing.
        assertTrue(Fields.KIND in constantsOf(Fields))
        assertTrue(Kinds.POI in constantsOf(Kinds))
        assertTrue(PointSymbols.CUSTOM in constantsOf(PointSymbols))
        assertTrue(Colours.RED in constantsOf(Colours))
    }
}
