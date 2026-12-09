package ostie.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ostie.core.grid.CoordinateFormat
import ostie.core.grid.LatLon

/** The position panel (F-23): the place it was opened on, and the format selected. */
data class FormatsState(
    val place: LatLon,
    val selected: Int,
)

/**
 * The position under the crosshair in the three formats (F-23). One is selected; it can be copied,
 * or made the format the app shows. Works by touch and, through MainActivity, with buttons only
 * (F-05): up/down to select, A to copy, X to show, B to close.
 */
@Composable
fun FormatsPanel(
    state: FormatsState,
    shown: CoordinateFormat,
    onSelect: (Int) -> Unit,
    onCopy: () -> Unit,
    onShow: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = TextStyle(color = Color(0xFF222222), fontFamily = FontFamily.Monospace, fontSize = 16.sp)
    Column(
        modifier
            .fillMaxWidth()
            .background(Color(0xF2FFFFFF), RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CoordinateFormat.entries.forEachIndexed { i, format ->
            val selected = i == state.selected
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(
                        if (selected) Color(0xFFDCE8F5) else Color.Transparent,
                        RoundedCornerShape(8.dp),
                    ).clickable { onSelect(i) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    format.format(state.place),
                    style = if (selected) text.copy(fontWeight = FontWeight.Bold) else text,
                    modifier = Modifier.weight(1f),
                )
                // Marks the format the app shows now.
                if (format == shown) BasicText("●", style = text.copy(color = Color(0xFF2B6CB0)))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PanelButton(keyLabel("A", stringResource(R.string.copy)), primary = true, onCopy)
            PanelButton(keyLabel("X", stringResource(R.string.show)), primary = false, onShow)
            PanelButton(keyLabel("B", stringResource(R.string.close)), primary = false, onClose)
        }
    }
}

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
                color = if (primary) Color.White else Color(0xFF2B6CB0),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            ),
        modifier =
            Modifier
                .background(if (primary) Color(0xFF2B6CB0) else Color(0xFFE8EEF5), RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
    )
}
