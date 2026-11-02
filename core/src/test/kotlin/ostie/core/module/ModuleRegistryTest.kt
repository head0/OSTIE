package ostie.core.module

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModuleRegistryTest {

    @Test
    fun enSoloLesModulesDeGroupeSontInactifs() {
        val registry = BuiltinModules.registry()
        val solo = registry.bindings(isGroup = false)
        assertEquals("carnet.poser-point", solo[Button.VOLUME_UP]?.id)
        assertEquals("navigation.changer-mode", solo[Button.VOLUME_DOWN]?.id)
        assertNull(solo[Button.PTT])
        assertNull(solo[Button.SOS])

        val group = registry.bindings(isGroup = true)
        assertEquals("ptt.parler", group[Button.PTT]?.id)
        assertEquals("sos.declencher", group[Button.SOS]?.id)
    }

    @Test
    fun lesReglagesDeLUtilisateurPriment() {
        val registry = BuiltinModules.registry()
        val bindings = registry.bindings(isGroup = false, overrides = mapOf(Button.VOLUME_UP to "navigation.recentrer"))
        assertEquals("navigation.recentrer", bindings[Button.VOLUME_UP]?.id)
    }

    @Test
    fun refuseLesDoublons() {
        val registry = BuiltinModules.registry()
        val clash = object : OstieModule {
            override val id = "autre-carnet"
            override val objectKinds = setOf("poi")
        }
        assertFailsWith<IllegalArgumentException> { registry.register(clash) }
    }

    @Test
    fun evenementsConnusEtInconnus() {
        val registry = BuiltinModules.registry()
        assertTrue(registry.isKnownEvent("object.create"))
        assertTrue(registry.isKnownEvent("sos.alert"))
        assertFalse(registry.isKnownEvent("module.futur"))
    }
}
