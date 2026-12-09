package ostie.app

import ostie.core.module.BuiltinModules
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class LockScreenTest {
    private fun withDir(block: (File) -> Unit) {
        val dir = Files.createTempDirectory("lock").toFile()
        try {
            block(dir)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun D56_offByDefault() = withDir { assertFalse(LockScreenSetting(it).on) }

    @Test
    fun D56_theChoiceIsKeptAfterARestart() =
        withDir { dir ->
            LockScreenSetting(dir).on = true
            assertTrue(LockScreenSetting(dir).on)
            LockScreenSetting(dir).on = false
            assertFalse(LockScreenSetting(dir).on)
        }

    @Test
    fun D56_expertOff_noMenuLineAndBehindTheLockScreenEvenIfTheSettingIsOn() {
        assertFalse(BuiltinModules.LOCK_SCREEN in menuActions(expert = false))
        assertFalse(overLockScreen(expert = false, setting = true))
        // The expert line itself stays, or expert mode could not be turned back on.
        assertTrue(BuiltinModules.EXPERT_MODE in menuActions(expert = false))
    }

    @Test
    fun D56_expertOnAndSettingOn_overTheLockScreen() {
        assertTrue(BuiltinModules.LOCK_SCREEN in menuActions(expert = true))
        assertTrue(overLockScreen(expert = true, setting = true))
        assertFalse(overLockScreen(expert = true, setting = false))
    }

    @Test
    fun D56_turningExpertModeOffAndOnLeavesTheSettingAlone() =
        withDir { dir ->
            LockScreenSetting(dir).on = true
            ExpertSetting(dir).on = true
            ExpertSetting(dir).on = false
            assertTrue(LockScreenSetting(dir).on)
            ExpertSetting(dir).on = true
            assertTrue(LockScreenSetting(dir).on)
            assertEquals(true, overLockScreen(ExpertSetting(dir).on, LockScreenSetting(dir).on))
        }

    @Test
    fun D56_theMenuTextsExistInBothLanguagesAndSayTheState() {
        for (dir in listOf("values", "values-fr")) {
            val xml = File("src/main/res/$dir/strings.xml").readText()

            fun text(name: String) = Regex("""<string name="$name">([^<]+)""").find(xml)?.groupValues?.get(1)
            assertTrue(text("state_on") != null && text("state_off") != null && text("menu_lock_screen") != null, dir)
            assertNotEquals(text("state_on"), text("state_off"), dir)
            assertTrue(text("lock_screen_warning") != null, dir)
        }
    }
}
