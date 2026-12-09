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
