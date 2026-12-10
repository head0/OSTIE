package ostie.app

import android.view.KeyEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** D-71, D-74: the action wheel, its eight actions and how the keys drive it. */
class WheelTest {
    private val names = WheelAction.entries.map { textOf(it.label) }

    @Test
    fun D71_theEightActionsGoClockwiseFromTheTop() {
        assertEquals(
            listOf("Point", "Go there", "Measure", "Line", "Keep the map", "Area", "Track", "Copy position"),
            names,
        )
    }

    @Test
    fun anArrowSelectsTheActionOnItsSideOfTheWheel() {
        // From the top (Point), right goes round to Go there, then Measure, then stays there.
        assertEquals(1, wheelStep(0, WheelDirection.RIGHT))
        assertEquals(2, wheelStep(1, WheelDirection.RIGHT))
        assertEquals(2, wheelStep(2, WheelDirection.RIGHT))
        assertEquals(0, wheelStep(0, WheelDirection.UP))
        // Left from the top goes the other way: Copy position, then Track.
        assertEquals(7, wheelStep(0, WheelDirection.LEFT))
        assertEquals(6, wheelStep(7, WheelDirection.LEFT))
        assertEquals(6, wheelStep(6, WheelDirection.LEFT))
        // Down from the right side reaches the bottom (Keep the map) and stays.
        assertEquals(3, wheelStep(2, WheelDirection.DOWN))
        assertEquals(4, wheelStep(3, WheelDirection.DOWN))
        assertEquals(4, wheelStep(4, WheelDirection.DOWN))
        // Straight across: one step clockwise, never stuck.
        assertEquals(1, wheelStep(0, WheelDirection.DOWN))
        assertEquals(5, wheelStep(4, WheelDirection.UP))
    }

    @Test
    fun D64_everyActionIsReachedWithTheArrowsFromTheFirst() {
        val reached = mutableSetOf(0)
        var front = setOf(0)
        while (front.isNotEmpty()) {
            front = front.flatMap { s -> WheelDirection.entries.map { wheelStep(s, it) } }.toSet() - reached
            reached += front
        }
        assertEquals(WheelAction.entries.indices.toSet(), reached)
    }

    @Test
    fun theKeysOfTheWheel() {
        assertEquals(WheelKey.Select(1), wheelKey(KeyEvent.KEYCODE_DPAD_RIGHT, 0))
        assertEquals(WheelKey.Select(4), wheelKey(KeyEvent.KEYCODE_DPAD_DOWN, 3))
        // The volume keys go round: + backwards, − forwards, like up and down in a list.
        assertEquals(WheelKey.Select(7), wheelKey(KeyEvent.KEYCODE_VOLUME_UP, 0))
        assertEquals(WheelKey.Select(0), wheelKey(KeyEvent.KEYCODE_VOLUME_DOWN, 7))
        for (key in listOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A)) {
            assertEquals(WheelKey.Confirm, wheelKey(key, 2))
        }
        for (key in listOf(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_B)) {
            assertEquals(WheelKey.Close, wheelKey(key, 2))
        }
        assertNull(wheelKey(KeyEvent.KEYCODE_BUTTON_X, 2))
    }

    @Test
    fun D71_volumeUpShortDropsAPointLongOpensTheWheel() {
        assertEquals(VolumeUp.DROP_POINT, volumeUp(longPress = false))
        assertEquals(VolumeUp.OPEN_WHEEL, volumeUp(longPress = true))
    }

    @Test
    fun L1_everyActionOfTheWheelIsWiredNow() {
        assertEquals(emptyList(), WheelAction.entries.filter { it.coming })
    }

    @Test
    fun L1b_whileMeasuringLineKeepsTheMeasureAsALine() {
        assertEquals(R.string.wheel_line, wheelLabel(WheelAction.LINE, WheelState()))
        assertEquals(R.string.wheel_keep_as_line, wheelLabel(WheelAction.LINE, WheelState(measuring = true)))
        assertEquals("Keep as a line", textOf(R.string.wheel_keep_as_line))
        assertTrue(textOf(R.string.wheel_keep_as_line, "values-fr")!!.isNotBlank())
    }
}
