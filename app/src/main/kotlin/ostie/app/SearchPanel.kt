package ostie.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ostie.core.search.Hit
import kotlin.math.roundToInt

/** What the search shows (F-21): the text typed so far, what it found, and the result selected. */
data class SearchState(
    val query: String = "",
    val hits: List<Hit> = emptyList(),
    val selected: Int = 0,
)

/**
 * "Search and go to" (F-21): one line to type or paste into, the results under it. Sits at the top
 * of the screen so the keyboard does not cover it, in landscape too. Works by touch (tap a result)
 * and with buttons only (F-05): up/down to select, A or Enter to go, B or Back to close.
 */
@Composable
fun SearchPanel(
    state: SearchState,
    onQuery: (String) -> Unit,
    onSelect: (Int) -> Unit,
    onGo: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = TextStyle(color = Look.TEXT, fontSize = Look.LINE)
    val muted = text.copy(color = Look.MUTED, fontSize = Look.SMALL)
    // Coordinates are mostly digits: the digit pad has bigger keys, one touch brings the letters back.
    var digits by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val list = rememberLazyListState()
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(state.selected, state.hits) {
        if (state.hits.isNotEmpty()) list.animateScrollToItem(state.selected)
    }
    BackHandler(onBack = onClose)

    Column(
        modifier
            .fillMaxWidth()
            .background(Look.SHEET, Look.CORNERS)
            .onPreviewKeyEvent { handleKey(it, state, onSelect, onGo, onClose) }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .weight(1f)
                    .background(Look.RAISED, Look.CORNERS)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
            ) {
                if (state.query.isEmpty()) BasicText(stringResource(R.string.search_hint), style = muted)
                BasicTextField(
                    state.query,
                    onQuery,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    textStyle = text,
                    cursorBrush = SolidColor(Look.TEXT),
                    singleLine = true,
                    keyboardOptions =
                        KeyboardOptions(
                            autoCorrectEnabled = false,
                            keyboardType = if (digits) KeyboardType.Number else KeyboardType.Text,
                            imeAction = ImeAction.Search,
                        ),
                    keyboardActions = KeyboardActions(onSearch = { onGo(state.selected) }),
                )
            }
            PanelButton(if (digits) "ABC" else "123", primary = false) { digits = !digits }
            PanelButton(keyLabel("B", stringResource(R.string.close)), primary = false, onClose)
        }
        if (state.hits.isEmpty() && state.query.isNotBlank()) {
            BasicText(stringResource(R.string.search_nothing), style = muted)
        }
        LazyColumn(state = list) {
            itemsIndexed(state.hits) { i, hit ->
                val selected = i == state.selected
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(if (selected) Look.SELECTED else Color.Transparent, Look.CORNERS)
                        .clickable { onGo(i) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        hit.title,
                        style = if (selected) text.copy(fontWeight = FontWeight.Bold) else text,
                        modifier = Modifier.weight(1f),
                    )
                    BasicText(formatDistance(hit.distanceMeters), style = muted, softWrap = false)
                }
            }
        }
    }
}

/** Consumes the keys that drive the search; every other key goes to the text field. */
private fun handleKey(
    event: KeyEvent,
    state: SearchState,
    onSelect: (Int) -> Unit,
    onGo: (Int) -> Unit,
    onClose: () -> Unit,
): Boolean {
    val down = event.type == KeyEventType.KeyDown
    when (event.key) {
        Key.DirectionUp, Key.VolumeUp -> if (down) onSelect(state.selected - 1)
        Key.DirectionDown, Key.VolumeDown -> if (down) onSelect(state.selected + 1)
        Key.ButtonA, Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> if (down) onGo(state.selected)
        Key.ButtonB, Key.Escape -> if (down) onClose()
        else -> return false
    }
    return true
}

/** "350 m", "4.2 km", "128 km". */
internal fun formatDistance(meters: Double): String =
    when {
        meters < 1000 -> "${meters.roundToInt()} m"
        meters < 10_000 -> "${(meters / 100).roundToInt() / 10.0} km"
        else -> "${(meters / 1000).roundToInt()} km"
    }
