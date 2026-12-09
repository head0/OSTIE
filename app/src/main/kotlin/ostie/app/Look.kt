package ostie.app

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The one look of the app's panels (D-59, point 5): dark grey, white text, the same corners. The panels on
 * the map are the reference (D-58); the menu and the panels that open over the map take the same black,
 * more opaque, so that a page of text stays readable over a photo in the sun. `OneLookTest` checks it.
 */
internal object Look {
    /** The panels and buttons on the map: position, navigation, measure. */
    val PANEL = Color(0xB3000000)

    /** The menu and the search, position formats, symbols and maps panels. */
    val SHEET = Color(0xF2000000)

    val TEXT = Color.White

    /** Secondary text, and the titles of the panels. */
    val MUTED = Color(0xFFC8C8C8)

    /** The selected line and the main button, everywhere: a grey, so that no colour of the map is taken for it. */
    val SELECTED = Color(0x40FFFFFF)

    /** The other buttons, the fields to type in, and the groups of the menu. */
    val RAISED = Color(0x1FFFFFFF)

    val ERROR = Color(0xFFFFB4AB)

    val CORNERS = RoundedCornerShape(6.dp)

    /** The two sizes of the menu and the panels: lines, buttons and fields; titles and secondary text. */
    val LINE = 16.sp
    val SMALL = 13.sp

    /** The panels on the map keep their sizes (D-58): their text, their big figures, the map buttons. */
    val READOUT = 15.sp
    val FIGURE = 22.sp
    val MAP_BUTTON = 14.sp

    /** The terrain profile of the measure panel: the ground, the line of sight clear or blocked. */
    val GROUND = Color(0x66FFFFFF)
    val SIGHT_CLEAR = Color(0xFF7CFC9A)
    val SIGHT_BLOCKED = Color(0xFFFFD166)
}
