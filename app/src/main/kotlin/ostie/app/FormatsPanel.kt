package ostie.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** A button of the older panels (search, maps, symbols). The position formats moved to the short menu's panel in block I4. */
@Composable
internal fun PanelButton(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
) {
    BasicText(
        label,
        style =
            TextStyle(
                color = Look.TEXT,
                fontSize = Look.LINE,
                fontWeight = FontWeight.Bold,
            ),
        modifier =
            Modifier
                .background(if (primary) Look.SELECTED else Look.RAISED, Look.CORNERS)
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
    )
}
