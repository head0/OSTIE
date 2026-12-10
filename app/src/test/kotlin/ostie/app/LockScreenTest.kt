package ostie.app

import ostie.core.module.BuiltinModules
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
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
    fun D72_theLineIsForEveryoneAndTheSavedValueIsKept() =
        withDir { dir ->
            assertTrue(BuiltinModules.LOCK_SCREEN in menuActions())
            // Chosen while expert mode existed: still on, and the old expert file is left alone.
            LockScreenSetting(dir).on = true
            File(dir, "expert-mode").createNewFile()
            assertTrue(LockScreenSetting(dir).on)
            assertTrue(File(dir, "expert-mode").exists())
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
