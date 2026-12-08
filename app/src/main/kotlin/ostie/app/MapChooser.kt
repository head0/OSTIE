package ostie.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import ostie.core.map.TileArea
import ostie.core.map.TileSource

/** One line of the Maps screen: a way to get a map (D-29). */
sealed interface MapRow {
    /** A ready-made region of the catalogue, to download. */
    data class Region(
        val entry: CatalogueEntry,
    ) : MapRow

    /** A source the user added by its address: cut the area on screen out of it. */
    data class Source(
        val source: TileSource,
    ) : MapRow

    /** A map file made elsewhere, picked on the phone. */
    data object Import : MapRow

    data object AddSource : MapRow
}

/** What the Maps screen shows (D-23, D-29). */
sealed interface ChooserState {
    data class Browsing(
        /** `null` while the catalogue has not answered yet. */
        val regions: List<CatalogueEntry>?,
        val sources: List<TileSource>,
        val selected: Int,
        /** No answer from the catalogue: the other ways still work. */
        val offline: Boolean = false,
        /** Why the last try did not work, if it did not. */
        val message: String? = null,
    ) : ChooserState {
        val rows: List<MapRow>
            get() =
                regions.orEmpty().map(MapRow::Region) + sources.map(MapRow::Source) + MapRow.Import +
                    MapRow.AddSource
    }

    data class AddingSource(
        val name: String = "",
        val address: String = "",
        val message: String? = null,
    ) : ChooserState

    /** About to cut `area` out of `source`: how much it is, before anything is downloaded (F-25). */
    data class Cutting(
        val source: TileSource,
        val area: TileArea,
        /** Weight of one tile, measured on a few; `null` while they are fetched. */
        val tileBytes: Long? = null,
        val message: String? = null,
    ) : ChooserState {
        val tiles: Long get() = area.count()
    }

    data class Downloading(
        val name: String,
        /** 0..1, or `null` while unknown or while the file is checked. */
        val progress: Float?,
    ) : ChooserState
}

private val TEXT = TextStyle(color = Color(0xFF222222), fontSize = 16.sp)
private val MUTED = TEXT.copy(color = Color(0xFF666666), fontSize = 13.sp)
private val ERROR = TEXT.copy(color = Color(0xFFB3261E))

/**
 * The Maps screen (D-29): every way to get a map, in one list. Works by touch and, through
 * [MapsController], with buttons only (F-05): up/down to select, A to confirm, X to forget a
 * source, B to go back or close.
 */
@Composable
fun MapChooser(
    maps: MapsController,
    state: ChooserState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Color(0xF2FFFFFF), RoundedCornerShape(12.dp))
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BasicText(
            stringResource(R.string.choose_map_title),
            style = TEXT.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
        )
        when (state) {
            is ChooserState.Browsing -> Browsing(maps, state)
            is ChooserState.AddingSource -> AddingSource(maps, state)
            is ChooserState.Cutting -> Cutting(maps, state)
            is ChooserState.Downloading -> Downloading(maps, state)
        }
    }
}

@Composable
private fun Browsing(
    maps: MapsController,
    state: ChooserState.Browsing,
) {
    val note =
        when {
            state.regions == null -> R.string.choose_map_loading
            state.offline -> R.string.no_connection
            else -> R.string.choose_map_wifi
        }
    BasicText(stringResource(note), style = MUTED)
    state.rows.forEachIndexed { i, row ->
        val selected = i == state.selected
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (selected) Color(0xFFDCE8F5) else Color.Transparent, RoundedCornerShape(8.dp))
                .clickable { maps.select(i) }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val (label, detail) =
                when (row) {
                    is MapRow.Region ->
                        row.entry.name to
                            stringResource(R.string.size_mb, row.entry.downloadBytes / 1_000_000)
                    is MapRow.Source -> row.source.name to stringResource(R.string.source_cut_here)
                    MapRow.Import -> stringResource(R.string.import_file) to ""
                    MapRow.AddSource -> stringResource(R.string.source_add) to ""
                }
            // The name wraps if it must; what is on the right always stays on one line.
            BasicText(
                label,
                style = if (selected) TEXT.copy(fontWeight = FontWeight.Bold) else TEXT,
                modifier = Modifier.weight(1f),
            )
            BasicText(detail, style = MUTED, softWrap = false)
        }
    }
    state.message?.let { BasicText(it, style = ERROR) }
    val action =
        when (state.rows[state.selected]) {
            is MapRow.Region -> R.string.download
            is MapRow.Source -> R.string.source_cut
            MapRow.Import -> R.string.choose
            MapRow.AddSource -> R.string.choose
        }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelButton("A · " + stringResource(action), primary = true, maps::confirm)
        if (state.rows[state.selected] is MapRow.Source) {
            PanelButton("X · " + stringResource(R.string.source_forget), primary = false, maps::removeSelected)
        }
        PanelButton("B · " + stringResource(R.string.close), primary = false, maps::close)
    }
}

@Composable
private fun AddingSource(
    maps: MapsController,
    state: ChooserState.AddingSource,
) {
    BasicText(stringResource(R.string.source_explain), style = MUTED)
    Field(state.name, stringResource(R.string.source_name)) { maps.edit(it, state.address) }
    Field(state.address, "https://…/{z}/{x}/{y}.png") { maps.edit(state.name, it) }
    BasicText(stringResource(R.string.source_terms), style = MUTED)
    state.message?.let { BasicText(it, style = ERROR) }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelButton("A · " + stringResource(R.string.source_add_confirm), primary = true, maps::confirm)
        PanelButton("B · " + stringResource(R.string.back), primary = false, maps::back)
    }
}

/** One line to type in, with a hint while it is empty. */
@Composable
private fun Field(
    value: String,
    hint: String,
    onChange: (String) -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFFE8EEF5), RoundedCornerShape(8.dp))
            .padding(10.dp),
    ) {
        if (value.isEmpty()) BasicText(hint, style = TEXT.copy(color = Color(0xFF888888)))
        BasicTextField(value, onChange, Modifier.fillMaxWidth(), textStyle = TEXT, singleLine = true)
    }
}

@Composable
private fun Cutting(
    maps: MapsController,
    state: ChooserState.Cutting,
) {
    val tooMany = state.tiles > MapsController.MAX_TILES
    BasicText(stringResource(R.string.cut_title, state.source.name), style = TEXT.copy(fontWeight = FontWeight.Bold))
    BasicText(stringResource(R.string.cut_area), style = MUTED)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicText(
            stringResource(R.string.cut_detail, state.area.minZoom, state.area.maxZoom),
            style = TEXT,
            modifier = Modifier.weight(1f),
        )
        PanelButton("▲", primary = false) { maps.detail(1) }
        PanelButton("▼", primary = false) { maps.detail(-1) }
    }
    val megabytes = state.tileBytes?.let { it * state.tiles / 1_000_000 }
    BasicText(
        if (megabytes == null) {
            stringResource(R.string.cut_measuring, state.tiles)
        } else {
            stringResource(R.string.cut_size, state.tiles, megabytes.coerceAtLeast(1))
        },
        style = TEXT,
    )
    if (tooMany) BasicText(stringResource(R.string.cut_too_many), style = ERROR)
    BasicText(stringResource(R.string.source_terms), style = MUTED)
    state.message?.let { BasicText(it, style = ERROR) }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!tooMany) PanelButton("A · " + stringResource(R.string.download), primary = true, maps::confirm)
        PanelButton("B · " + stringResource(R.string.back), primary = false, maps::back)
    }
}

@Composable
private fun Downloading(
    maps: MapsController,
    state: ChooserState.Downloading,
) {
    val progress = state.progress
    BasicText(
        if (progress == null) {
            stringResource(R.string.map_checking, state.name)
        } else {
            stringResource(R.string.map_downloading, state.name, (progress * 100).toInt())
        },
        style = TEXT,
    )
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        PanelButton("B · " + stringResource(R.string.cancel), primary = false, maps::close)
    }
}
