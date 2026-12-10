package ostie.app

import kotlin.test.Test
import kotlin.test.assertEquals

/** Block I4: the search's own digit pad, with keys big enough for gloves. */
class SearchPadTest {
    @Test
    fun theKeysOfThePadTypeDigitsASpaceAndRubOut() {
        assertEquals(listOf("1", "2", "3", PAD_ERASE, "4", "5", "6", PAD_SPACE, "7", "8", "9", "0"), PAD_KEYS)
        assertEquals("7", padTyped("", "7"))
        assertEquals("47 ", padTyped("47", PAD_SPACE))
        assertEquals("47 1", padTyped("47 12", PAD_ERASE))
        assertEquals("", padTyped("", PAD_ERASE))
    }
}
