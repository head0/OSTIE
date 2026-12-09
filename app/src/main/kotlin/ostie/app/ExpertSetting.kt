package ostie.app

import java.io.File

/**
 * Whether expert mode is on (D-51): off by default, and the choice survives a restart (D-48). Off,
 * getting a map is the list of regions and nothing else; on, the other ways show up. The settings
 * of later blocks that only experts see (D-55, D-56) hang on this one.
 */
class ExpertSetting(
    dir: File,
) {
    private val flag = File(dir, "expert-mode")

    var on: Boolean
        get() = flag.exists()
        set(value) {
            if (value) flag.createNewFile() else flag.delete()
        }
}

/**
 * Whether OSTIE shows over the lock screen (D-56): off by default, kept after a restart. It acts only
 * while expert mode is on ([overLockScreen]); turning expert mode off does not change this choice.
 */
class LockScreenSetting(
    dir: File,
) {
    private val flag = File(dir, "over-lock-screen")

    var on: Boolean
        get() = flag.exists()
        set(value) {
            if (value) flag.createNewFile() else flag.delete()
        }
}

/** The phone stays locked for everything else: this only lets OSTIE's own window show over the lock screen. */
fun overLockScreen(
    expert: Boolean,
    setting: Boolean,
): Boolean = expert && setting
