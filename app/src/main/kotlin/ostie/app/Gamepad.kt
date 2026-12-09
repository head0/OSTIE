package ostie.app

import android.view.InputDevice
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

/**
 * Whether a gamepad is connected (D-59): the letters of its buttons are written on the screen only then.
 * Set by the activity at start and whenever an input device comes or goes.
 */
val LocalGamepad = compositionLocalOf { false }

/** A button text with the gamepad button that does the same in front, when there is a gamepad. */
@Composable
fun keyLabel(
    key: String,
    text: String,
): String = withKey(key, text, LocalGamepad.current)

fun withKey(
    key: String,
    text: String,
    gamepad: Boolean,
): String = if (gamepad) "$key · $text" else text

/**
 * `sources` is one `InputDevice.getSources()` per device. A phone's volume keys come from a
 * keyboard-like device, which shares a bit with the gamepad source: the whole source must match.
 */
fun hasGamepad(sources: List<Int>): Boolean =
    sources.any {
        (it and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (it and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
    }

fun gamepadConnected(): Boolean =
    hasGamepad(
        InputDevice.getDeviceIds().toList().mapNotNull {
            InputDevice.getDevice(it)?.sources
        },
    )
