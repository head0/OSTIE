package ostie.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ostie.core.map.CatalogueEntry
import ostie.core.map.CatalogueFile
import ostie.core.map.InstalledMap
import ostie.core.map.MapPart
import ostie.core.map.TileArea
import ostie.core.map.TileSource
import ostie.core.map.missing
import ostie.core.map.toFetch
import ostie.core.map.updateAvailable

/** One line of the Maps screen: a way to get a map (D-29). */
sealed interface MapRow {
    /**
     * A map on the phone (D-53), listed in the order it is drawn in; `top` is the upper one.
     * `missing` are its files that are not there, `update` says the catalogue has another version,
     * `fetch` is what a press of Y gets when files are missing, and `entry` the region in the
     * catalogue (`null` offline or for a map that is not a region).
     */
    data class Installed(
        val map: InstalledMap,
        val top: Boolean,
        val bytes: Long,
        val missing: List<String>,
        val entry: CatalogueEntry?,
        val update: Boolean,
        val fetch: Map<String, CatalogueFile>,
    ) : MapRow {
        /** What Y downloads, in bytes: the region again, or the missing files. */
        val fixBytes: Long get() = if (update) entry?.downloadBytes ?: 0L else fetch.values.sumOf { it.bytes }
    }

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

/** An installed map with what is on the phone for it: the parts present and their weight. */
data class OnPhone(
    val map: InstalledMap,
    val present: Set<String>,
    val bytes: Long,
)

/** The label of a part of a region ([MapPart]) in the message that says what is missing. */
fun partLabel(part: String) =
    when (part) {
        MapPart.NAMES -> R.string.part_names
        MapPart.RELIEF -> R.string.part_relief
        MapPart.CONTOURS -> R.string.part_contours
        else -> R.string.part_map
    }

/** What the Maps screen shows (D-23, D-29). */
sealed interface ChooserState {
    data class Browsing(
        /** `null` while the catalogue has not answered yet. */
        val regions: List<CatalogueEntry>?,
        /** The maps on the phone, the upper one first (D-53). */
        val installed: List<OnPhone>,
        val sources: List<TileSource>,
        val selected: Int,
        /** Room left on the phone, in bytes. */
        val freeBytes: Long = 0L,
        /** No answer from the catalogue: the other ways still work. */
        val offline: Boolean = false,
        /** Why the last try did not work, if it did not. */
        val message: String? = null,
        /** Expert mode (D-51): without it the list is the maps on the phone and the regions, nothing else. */
        val expert: Boolean = false,
    ) : ChooserState {
        /** The selected line; `null` when the list is empty (no map yet, catalogue not answered, expert off). */
        val current: MapRow? get() = rows.getOrNull(selected)

        val rows: List<MapRow>
            get() =
                installed.mapIndexed { i, p ->
                    val entry = regions?.firstOrNull { it.id == p.map.regionId && p.map.regionId != null }
                    MapRow.Installed(
                        p.map,
                        top = i == 0,
                        bytes = p.bytes,
                        missing = p.map.missing(p.present),
                        entry = entry,
                        update = p.map.updateAvailable(entry),
                        fetch = p.map.toFetch(p.present, entry),
                    )
                } +
                    regions.orEmpty().map(MapRow::Region) +
                    // The sources stay stored while expert mode is off; they come back when it is on again.
                    if (expert) sources.map(MapRow::Source) + MapRow.Import + MapRow.AddSource else emptyList()
    }

    /** Asked before a map is deleted: it cannot be got back without downloading it again. */
    data class ConfirmDelete(
        val map: InstalledMap,
        val browsing: Browsing,
    ) : ChooserState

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
            // The list scrolls inside, so that its buttons stay in view in landscape; the other steps are short.
            .then(if (state is ChooserState.Browsing) Modifier else Modifier.verticalScroll(rememberScrollState())),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BasicText(
            stringResource(R.string.choose_map_title),
            style = TEXT.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
        )
        when (state) {
            is ChooserState.Browsing -> Browsing(maps, state)
            is ChooserState.ConfirmDelete -> ConfirmDelete(maps, state)
            is ChooserState.AddingSource -> AddingSource(maps, state)
            is ChooserState.Cutting -> Cutting(maps, state)
            is ChooserState.Downloading -> Downloading(maps, state)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ColumnScope.Browsing(
    maps: MapsController,
    state: ChooserState.Browsing,
) {
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val note =
            when {
                state.regions == null -> R.string.choose_map_loading
                state.offline -> R.string.no_connection
                else -> R.string.choose_map_wifi
            }
        BasicText(stringResource(note), style = MUTED)
        BasicText(stringResource(R.string.free_space, sizeText(state.freeBytes)), style = MUTED)
        state.rows.forEachIndexed { i, row ->
            val selected = i == state.selected
            val inView = remember { BringIntoViewRequester() }
            LaunchedEffect(selected) { if (selected) inView.bringIntoView() }
            // A small heading above the first line of each kind.
            val heading =
                when {
                    row is MapRow.Installed && i == 0 -> R.string.maps_installed
                    row is MapRow.Region && state.rows.getOrNull(i - 1) !is MapRow.Region -> R.string.maps_available
                    else -> null
                }
            heading?.let { BasicText(stringResource(it), style = MUTED.copy(fontWeight = FontWeight.Bold)) }
            Row(
                Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(inView)
                    .background(if (selected) Color(0xFFDCE8F5) else Color.Transparent, RoundedCornerShape(8.dp))
                    .clickable { maps.select(i) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // `notes` go under the name, in small type: where the map stands (D-53).
                var notes = ""
                val (label, detail) =
                    when (row) {
                        is MapRow.Installed -> {
                            notes =
                                listOfNotNull(
                                    stringResource(R.string.map_on_top).takeIf { row.top },
                                    stringResource(
                                        R.string.map_missing,
                                        row.missing.map { stringResource(partLabel(it)) }.joinToString(", "),
                                    ).takeIf { row.missing.isNotEmpty() },
                                    stringResource(R.string.map_update_available).takeIf { row.update },
                                ).joinToString(" · ")
                            row.map.name to sizeText(row.bytes)
                        }
                        is MapRow.Region ->
                            row.entry.name to
                                (
                                    (
                                        if (state.installed.any { it.map.regionId == row.entry.id }) {
                                            stringResource(R.string.map_installed_mark) + " · "
                                        } else {
                                            ""
                                        }
                                    ) + stringResource(R.string.size_mb, row.entry.downloadBytes / 1_000_000)
                                )
                        is MapRow.Source -> row.source.name to stringResource(R.string.source_cut_here)
                        MapRow.Import -> stringResource(R.string.import_file) to ""
                        MapRow.AddSource -> stringResource(R.string.source_add) to ""
                    }
                // The name wraps if it must; what is on the right always stays on one line.
                Column(Modifier.weight(1f)) {
                    BasicText(label, style = if (selected) TEXT.copy(fontWeight = FontWeight.Bold) else TEXT)
                    if (notes.isNotEmpty()) BasicText(notes, style = MUTED)
                }
                BasicText(detail, style = MUTED, softWrap = false)
            }
        }
        state.message?.let { BasicText(it, style = ERROR) }
    }
    val current = state.current
    val action =
        when (current) {
            is MapRow.Installed -> if (current.top) null else R.string.put_on_top
            is MapRow.Region -> R.string.download
            is MapRow.Source -> R.string.source_cut
            MapRow.Import -> R.string.choose
            MapRow.AddSource -> R.string.choose
            null -> null
        }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (action != null) PanelButton("A · " + stringResource(action), primary = true, maps::confirm)
        when (current) {
            is MapRow.Source ->
                PanelButton("X · " + stringResource(R.string.source_forget), primary = false, maps::removeSelected)
            is MapRow.Installed -> {
                val row = current
                // Y: the region again if the catalogue has a newer one, else only the files it lacks; the weight comes first.
                val fix =
                    when {
                        row.update -> R.string.map_update_action
                        row.fetch.isNotEmpty() -> R.string.map_fetch_action
                        else -> null
                    }
                if (fix != null) {
                    PanelButton(
                        "Y · " + stringResource(fix, (row.fixBytes + 999_999) / 1_000_000),
                        primary = false,
                        maps::fixSelected,
                    )
                }
                PanelButton("X · " + stringResource(R.string.delete), primary = false, maps::removeSelected)
            }
            else -> Unit
        }
        PanelButton("B · " + stringResource(R.string.close), primary = false, maps::close)
    }
}

@Composable
private fun ConfirmDelete(
    maps: MapsController,
    state: ChooserState.ConfirmDelete,
) {
    BasicText(stringResource(R.string.map_delete_ask, state.map.name), style = TEXT)
    BasicText(stringResource(R.string.map_delete_note), style = MUTED)
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelButton("A · " + stringResource(R.string.delete), primary = true, maps::confirm)
        PanelButton("B · " + stringResource(R.string.cancel), primary = false, maps::back)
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

/** A weight in megabytes, or in gigabytes from 1 GB: the free space is large, a map is not. */
@Composable
private fun sizeText(bytes: Long) =
    if (bytes >= 1_000_000_000) {
        stringResource(R.string.size_gb, bytes / 1_000_000_000)
    } else {
        stringResource(R.string.size_mb, (bytes + 999_999) / 1_000_000)
    }
