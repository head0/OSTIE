package ostie.app

import ostie.core.map.SeeThrough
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

    // Read once: the screen asks at every redraw (audit, finding 9).
    var on: Boolean = flag.exists()
        set(value) {
            if (value) flag.createNewFile() else flag.delete()
            field = value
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

    // Read once: the screen asks at every redraw (audit, finding 9).
    var on: Boolean = flag.exists()
        set(value) {
            if (value) flag.createNewFile() else flag.delete()
            field = value
        }
}

/**
 * The value of the fourth see-through step of an image map (D-55), in percent: one for the whole app,
 * kept after a restart. 50 % until the user changes it.
 */
class SeeThroughOwnSetting(
    dir: File,
) {
    private val file = File(dir, "see-through-own")

    var percent: Int =
        file
            .takeIf { it.exists() }
            ?.readText()
            ?.trim()
            ?.toIntOrNull() ?: SeeThrough.OWN_DEFAULT
        set(value) {
            file.writeText(value.toString())
            field = value
        }
}

/** The phone stays locked for everything else: this only lets OSTIE's own window show over the lock screen. */
fun overLockScreen(
    expert: Boolean,
    setting: Boolean,
): Boolean = expert && setting
