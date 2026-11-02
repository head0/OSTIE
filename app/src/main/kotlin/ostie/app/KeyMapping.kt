package ostie.app

import android.view.KeyEvent
import ostie.core.module.Button

/**
 * Turns Android keys into OSTIE buttons: the phone's volume keys, and any standard
 * gamepad (USB or Bluetooth), such as a Kishi or the future home-made grip.
 */
object KeyMapping {
    fun buttonFor(keyCode: Int): Button? =
        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> Button.VOLUME_UP
            KeyEvent.KEYCODE_VOLUME_DOWN -> Button.VOLUME_DOWN
            KeyEvent.KEYCODE_BUTTON_A -> Button.A
            KeyEvent.KEYCODE_BUTTON_B -> Button.B
            KeyEvent.KEYCODE_BUTTON_X -> Button.X
            KeyEvent.KEYCODE_BUTTON_Y -> Button.Y
            KeyEvent.KEYCODE_BUTTON_SELECT -> Button.FN
            KeyEvent.KEYCODE_BUTTON_START -> Button.HOME
            KeyEvent.KEYCODE_BUTTON_L1 -> Button.PTT
            KeyEvent.KEYCODE_BUTTON_R1 -> Button.SOS
            else -> null
        }
}
