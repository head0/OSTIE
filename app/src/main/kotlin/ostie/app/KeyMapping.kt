package ostie.app

import android.view.KeyEvent
import ostie.core.module.Button

/**
 * Traduit les touches Android en boutons OSTIE : boutons de volume du téléphone,
 * et toute manette standard (USB ou Bluetooth), comme une Kishi ou la future poignée maison.
 */
object KeyMapping {
    fun buttonFor(keyCode: Int): Button? = when (keyCode) {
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
