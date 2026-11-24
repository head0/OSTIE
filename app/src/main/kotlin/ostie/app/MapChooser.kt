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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ostie.core.map.CatalogueEntry

/** What the Maps screen shows (D-23, D-29). */
sealed interface ChooserState {
    data object Loading : ChooserState

    data object Offline : ChooserState

    data class Choosing(
        val regions: List<CatalogueEntry>,
        val selected: Int,
        /** Why the last download did not work, if it did not. */
        val message: String? = null,
    ) : ChooserState

    data class Downloading(
        val name: String,
        /** 0..1, or `null` while unknown or while the file is checked. */
        val progress: Float?,
    ) : ChooserState
}

/**
 * The Maps screen (D-29): every way to get a map ends here. The ready-made regions of the
 * catalogue, one selected, to download; or a map file made elsewhere, to import, which needs no
 * network. Works by touch and, through MainActivity, with buttons only (F-05): up/down to
 * select, A to confirm, X to import a file, B to close.
 */
@Composable
fun MapChooser(
    state: ChooserState,
    onSelect: (Int) -> Unit,
    onConfirm: () -> Unit,
    onImport: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = TextStyle(color = Color(0xFF222222), fontSize = 16.sp)
    val muted = text.copy(color = Color(0xFF666666), fontSize = 13.sp)
    Column(
        modifier
            .fillMaxWidth()
            .background(Color(0xF2FFFFFF), RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BasicText(
            stringResource(R.string.choose_map_title),
            style = text.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
        )
        when (state) {
            ChooserState.Loading -> {
                BasicText(stringResource(R.string.choose_map_loading), style = muted)
            }

            ChooserState.Offline -> {
                BasicText(stringResource(R.string.no_connection), style = text)
                Actions(stringResource(R.string.retry), onConfirm, onImport, stringResource(R.string.close), onClose)
            }

            is ChooserState.Choosing -> {
                BasicText(stringResource(R.string.choose_map_wifi), style = muted)
                state.regions.forEachIndexed { i, region ->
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
                        // The name wraps if it must; the size always stays on one line.
                        BasicText(
                            region.name,
                            style = if (selected) text.copy(fontWeight = FontWeight.Bold) else text,
                            modifier = Modifier.weight(1f),
                        )
                        BasicText(
                            stringResource(R.string.size_mb, region.bytes / 1_000_000),
                            style = muted,
                            softWrap = false,
                        )
                    }
                }
                state.message?.let { BasicText(it, style = text.copy(color = Color(0xFFB3261E))) }
                Actions(stringResource(R.string.download), onConfirm, onImport, stringResource(R.string.close), onClose)
            }

            is ChooserState.Downloading -> {
                val progress = state.progress
                BasicText(
                    if (progress == null) {
                        stringResource(R.string.map_checking, state.name)
                    } else {
                        stringResource(R.string.map_downloading, state.name, (progress * 100).toInt())
                    },
                    style = text,
                )
                Actions(null, {}, null, stringResource(R.string.cancel), onClose)
            }
        }
    }
}

/** The main action (A), importing a file (X) and the way out (B), shown with their gamepad letters. */
@Composable
private fun Actions(
    confirm: String?,
    onConfirm: () -> Unit,
    onImport: (() -> Unit)?,
    close: String,
    onClose: () -> Unit,
) {
    val style = TextStyle(color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (confirm != null) {
            BasicText(
                "A · $confirm",
                style = style,
                modifier =
                    Modifier
                        .background(Color(0xFF2B6CB0), RoundedCornerShape(8.dp))
                        .clickable(onClick = onConfirm)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
        if (onImport != null) {
            BasicText(
                "X · " + stringResource(R.string.import_file),
                style = style.copy(color = Color(0xFF2B6CB0)),
                modifier =
                    Modifier
                        .background(Color(0xFFE8EEF5), RoundedCornerShape(8.dp))
                        .clickable(onClick = onImport)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
        BasicText(
            "B · $close",
            // Three buttons on a narrow phone: the last one must not break in two lines.
            softWrap = false,
            style = style.copy(color = Color(0xFF2B6CB0)),
            modifier =
                Modifier
                    .background(Color(0xFFE8EEF5), RoundedCornerShape(8.dp))
                    .clickable(onClick = onClose)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}
