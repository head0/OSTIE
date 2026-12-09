package ostie.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Wide enough for the three groups side by side: a phone held in landscape. */
private val SIDE_BY_SIDE = 480.dp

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
    val text = TextStyle(color = Color(0xFF222222), fontSize = 15.sp)
    val titleStyle = TextStyle(color = Color(0xFF1F4E79), fontSize = 14.sp, fontWeight = FontWeight.Bold)

    @Composable
    fun Group(
        group: MenuGroup,
        first: Int,
        stacked: Boolean = false,
    ) {
        // Each group is a block of its own: a tinted background, a stronger title.
        Column(
            Modifier
                .then(if (stacked) Modifier.fillMaxWidth() else Modifier.width(IntrinsicSize.Max))
                .background(Color(0xFFDCE6F2), RoundedCornerShape(10.dp))
                .padding(horizontal = 2.dp, vertical = 4.dp),
        ) {
            // A title is not a line: it is never selected and does nothing when touched.
            BasicText(
                stringResource(group.title).uppercase(),
                style = titleStyle,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(start = 10.dp, top = 0.dp, bottom = 3.dp),
            )
            for (i in first until first + group.actions.size) {
                val line = lines[i]
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            if (i ==
                                selected
                            ) {
                                Color(0xFF9CC2EC)
                            } else {
                                Color.Transparent
                            },
                            RoundedCornerShape(8.dp),
                        ).clickable { onChoose(i) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BasicText(
                        stringResource(line.label),
                        style = text,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(1f),
                    )
                    line.state?.let {
                        BasicText(
                            stringResource(it),
                            style = text.copy(color = Color(0xFF2B6CB0), fontWeight = FontWeight.Bold),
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
                .background(Color(0xF2FFFFFF), RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val starts = groups.runningFold(0) { at, g -> at + g.actions.size }
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    groups.forEachIndexed { g, group -> Group(group, starts[g]) }
                }
            } else {
                // One width for the three blocks, so they line up.
                Column(Modifier.width(IntrinsicSize.Max), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    groups.forEachIndexed { g, group -> Group(group, starts[g], stacked = true) }
                }
            }
            BasicText(
                keyLabel("B", stringResource(R.string.close)),
                style = TextStyle(color = Color(0xFF2B6CB0), fontSize = 14.sp, fontWeight = FontWeight.Bold),
                modifier =
                    Modifier
                        .padding(top = 2.dp)
                        .background(Color(0xFFE8EEF5), RoundedCornerShape(8.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}
