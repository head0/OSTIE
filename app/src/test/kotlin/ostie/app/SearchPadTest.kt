package ostie.app

import kotlin.test.Test
import kotlin.test.assertEquals

/** Block I4: the search's own digit pad, with keys big enough for gloves. */
class SearchPadTest {
    @Test
    fun theKeysOfThePadTypeDigitsASpaceAndRubOut() {
        assertEquals("1234567890.$PAD_SPACE$PAD_ERASE", PAD_ROWS.flatten().joinToString(""))
        assertEquals("7", padTyped("", "7"))
        assertEquals("47 ", padTyped("47", PAD_SPACE))
        assertEquals("47 1", padTyped("47 12", PAD_ERASE))
        assertEquals("", padTyped("", PAD_ERASE))
        assertEquals("49.1", padTyped("49", ".") + "1")
    }
}
