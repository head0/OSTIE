package ostie.app

import ostie.core.module.BuiltinModules
import kotlin.test.Test
import kotlin.test.assertEquals

class MenuTest {
    @Test
    fun D44_everyActionOnAButtonHasItsMenuLine() {
        val onButtons =
            BuiltinModules
                .registry()
                .bindings(isGroup = false)
                .values
                .map { it.id }
        // The menu itself, and the display modes, which do nothing yet: the block that makes them
        // work removes NEXT_MODE from here.
        val noLine = setOf(BuiltinModules.MENU, BuiltinModules.NEXT_MODE)
        assertEquals(emptyList(), onButtons - MENU_ACTIONS.toSet() - noLine)
    }
}
