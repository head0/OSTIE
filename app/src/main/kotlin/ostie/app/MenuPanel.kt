package ostie.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Wide enough for the three groups side by side: a phone held in landscape. */
private val SIDE_BY_SIDE = 480.dp

/**
 * Height of a line. Side by side, the five lines of the tallest group fit the 360 dp of a phone's height
 * near the 48 dp Android advises for a touch; stacked, the 13 lines of expert mode must fit 640 dp.
 */
private val ROW_SIDE_BY_SIDE = 44.dp
private val ROW_STACKED = 27.dp

/**
 * Every action of the app (D-44) in titled groups (D-59), one line each. Works by touch and, through
 * MainActivity, with buttons only (F-05): arrows to select, confirm to do it, close or menu to close.
 * Side by side when the screen is wide, one under the other when it is not; a line never wraps.
 * `lines` is flat, in the order of the groups' actions.
 */
@Composable
fun MenuPanel(
    groups: List<MenuGroup>,
    lines: List<MenuLine>,
    selected: Int,
    onChoose: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = TextStyle(color = Look.TEXT, fontSize = Look.LINE)
    val titleStyle = TextStyle(color = Look.TEXT, fontSize = Look.SMALL, fontWeight = FontWeight.Bold)

    @Composable
    fun Group(
        group: MenuGroup,
        first: Int,
        row: Dp,
        stacked: Boolean = false,
    ) {
        // Each group is a block of its own, a little lighter than the menu, with a white title (D-59).
        Column(
            Modifier
                .then(if (stacked) Modifier.fillMaxWidth() else Modifier.width(IntrinsicSize.Max))
                .background(Look.RAISED, Look.CORNERS)
                .padding(vertical = 2.dp),
        ) {
            // A title is not a line: it is never selected and does nothing when touched.
            BasicText(
                stringResource(group.title).uppercase(),
                style = titleStyle,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(start = 8.dp, top = 2.dp, bottom = 2.dp),
            )
            for (i in first until first + group.actions.size) {
                val line = lines[i]
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = row)
                        .background(if (i == selected) Look.SELECTED else Color.Transparent, Look.CORNERS)
                        .clickable { onChoose(i) }
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        stringResource(line.label),
                        style = text,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(1f),
                    )
                    // A setting that is on is in bold; white either way, so that it reads on a selected line too.
                    line.state?.let {
                        BasicText(
                            stringResource(it),
                            style = if (it == R.string.state_on) text.copy(fontWeight = FontWeight.Bold) else text,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier) {
        val wide = maxWidth >= SIDE_BY_SIDE
        Column(
            Modifier
                .background(Look.SHEET, Look.CORNERS)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val starts = groups.runningFold(0) { at, g -> at + g.actions.size }
            val close = @Composable {
                PanelButton(
                    keyLabel("B", stringResource(R.string.close)),
                    primary = false,
                    onClose,
                )
            }
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    groups.forEachIndexed { g, group ->
                        // Close sits under the shortest group, the last one, so that the lines can be taller.
                        if (g < groups.lastIndex) {
                            Group(group, starts[g], ROW_SIDE_BY_SIDE)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Group(group, starts[g], ROW_SIDE_BY_SIDE)
                                close()
                            }
                        }
                    }
                }
            } else {
                // One width for the three groups, so they line up.
                Column(Modifier.width(IntrinsicSize.Max), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    groups.forEachIndexed { g, group -> Group(group, starts[g], ROW_STACKED, stacked = true) }
                }
                close()
            }
        }
    }
}
