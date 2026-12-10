package ostie.app

import java.io.File
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A7 (D-63, audit finding 27): the world map that goes into the APK is opened and checked the way
 * OSTIE checks a map before installing it. CI builds the map before this test runs; a local build
 * without it skips the test, as it still makes an APK with no world map.
 */
class WorldMapTest {
    private val world = File("src/main/assets/map/world.pmtiles")

    @Test
    fun A7_theWorldMapPackedInTheApkOpens() {
        if (!world.exists()) {
            assertTrue(System.getenv("CI") == null, "CI must build the world map before the app tests")
            return
        }
        assertNull(MapFiles.fault(world))
    }
}
