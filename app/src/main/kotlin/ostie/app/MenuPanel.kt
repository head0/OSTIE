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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Lines per column of the menu, which has two. */
fun menuRows(items: Int): Int = (items + 1) / 2

/**
 * Every action of the app (D-44). Works by touch and, through MainActivity, with
 * buttons only (F-05): up/down to select, A to do it, B or START to close.
 */
@Composable
fun MenuPanel(
    items: List<String>,
    selected: Int,
    onChoose: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = TextStyle(color = Color(0xFF222222), fontSize = 17.sp)
    Column(
        modifier
            .fillMaxWidth()
            .background(Color(0xF2FFFFFF), RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Two columns: in one, the lines do not fit the height of a phone held in landscape.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (column in items.indices.chunked(menuRows(items.size))) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (i in column) {
                        BasicText(
                            items[i],
                            style = if (i == selected) text.copy(fontWeight = FontWeight.Bold) else text,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (i == selected) Color(0xFFDCE8F5) else Color.Transparent,
                                        RoundedCornerShape(8.dp),
                                    ).clickable { onChoose(i) }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                        )
                    }
                }
            }
        }
        BasicText(
            "B · " + stringResource(R.string.close),
            style = TextStyle(color = Color(0xFF2B6CB0), fontSize = 15.sp, fontWeight = FontWeight.Bold),
            modifier =
                Modifier
                    .padding(top = 4.dp)
                    .background(Color(0xFFE8EEF5), RoundedCornerShape(8.dp))
                    .clickable(onClick = onClose)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}
