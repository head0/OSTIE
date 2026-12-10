package ostie.core.module

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModuleRegistryTest {
    @Test
    fun F05_groupModulesAreInactiveInSolo() {
        val registry = BuiltinModules.registry()
        val solo = registry.bindings(isGroup = false)
        assertEquals(BuiltinModules.DROP_POINT, solo[Button.VOLUME_UP]?.id)
        assertEquals(BuiltinModules.NEXT_VIEW, solo[Button.VOLUME_DOWN]?.id)
        assertEquals(BuiltinModules.MAP_PANEL, solo[Button.Y]?.id)
        assertNull(solo[Button.PTT])
        assertNull(solo[Button.SOS])

        val group = registry.bindings(isGroup = true)
        assertEquals(BuiltinModules.PTT_TALK, group[Button.PTT]?.id)
        assertEquals(BuiltinModules.SOS_TRIGGER, group[Button.SOS]?.id)
    }

    @Test
    fun F05_userSettingsWin() {
        val registry = BuiltinModules.registry()
        val bindings =
            registry.bindings(
                isGroup = false,
                overrides = mapOf(Button.VOLUME_UP to BuiltinModules.RECENTER),
            )
        assertEquals(BuiltinModules.RECENTER, bindings[Button.VOLUME_UP]?.id)
    }

    @Test
    fun rejectsDuplicates() {
        val registry = BuiltinModules.registry()
        val clash =
            object : OstieModule {
                override val id = "other-notebook"
                override val objectKinds = setOf("poi")
            }
        assertFailsWith<IllegalArgumentException> { registry.register(clash) }
    }

    @Test
    fun knownAndUnknownEvents() {
        val registry = BuiltinModules.registry()
        assertTrue(registry.isKnownEvent("object.create"))
        assertTrue(registry.isKnownEvent("sos.alert"))
        assertFalse(registry.isKnownEvent("module.future"))
    }
}
