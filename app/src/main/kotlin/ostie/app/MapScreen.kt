package ostie.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.maplibre.android.maps.MapView
import ostie.core.grid.CoordinateFormat

// The space left between the panels and the grid numbers that start after them (D-58).
private val PANELS_GAP = 6.dp

/** Position under the crosshair: full MGRS, and the short reference when it is unambiguous (F-15). */
data class MapPosition(
    val full: String,
    val short: String?,
    /** Altitude of the ground there, in metres, when the region has a relief file (D-19). */
    val altitude: Int? = null,
)

/**
 * The map screen. MapLibre only exists as an Android view, so Compose hosts it as is:
 * no wrapper library to maintain (D-12, D-13). On top: the crosshair that marks where a point
 * will be dropped (F-03) and the position under it.
 */
@Composable
fun MapScreen(
    mapView: MapView,
    position: MapPosition?,
    maps: MapsController,
    onOpenChooser: () -> Unit,
    search: SearchState?,
    onOpenSearch: () -> Unit,
    onQuery: (String) -> Unit,
    onSelectHit: (Int) -> Unit,
    onGoToHit: (Int) -> Unit,
    onCloseSearch: () -> Unit,
    nav: NavInfo?,
    onRecenter: () -> Unit,
    onToggleNav: () -> Unit,
    formats: FormatsState?,
    shownFormat: CoordinateFormat,
    onOpenFormats: () -> Unit,
    onSelectFormat: (Int) -> Unit,
    onCopyPosition: () -> Unit,
    onShowFormat: () -> Unit,
    onCloseFormats: () -> Unit,
    measure: MeasureInfo?,
    terrain: TerrainInfo?,
    menuItems: List<String>?,
    menuSelected: Int,
    onOpenMenu: () -> Unit,
    onChooseMenu: (Int) -> Unit,
    onCloseMenu: () -> Unit,
    symbols: SymbolsState?,
    onSelectSymbol: (Int) -> Unit,
    onGlyph: (String) -> Unit,
    onChooseSymbol: () -> Unit,
    onDeletePoint: () -> Unit,
    onCloseSymbols: () -> Unit,
    /** Right and bottom edge of the panels at the top left, in pixels from the screen's corner (D-58). */
    onPanelsMeasured: (right: Int, bottom: Int) -> Unit,
) {
    val chooser = maps.state
    val gap = with(LocalDensity.current) { PANELS_GAP.toPx() }
    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        Crosshair(Modifier.align(Alignment.Center))
        // Everything on top of the map keeps clear of the system bars and the camera cut-out, in
        // any orientation. Layout: position then navigation top-left, MapLibre's compass top-right,
        // OpenStreetMap credit bottom-left (must stay visible, ODbL), buttons bottom-right.
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Column(
                Modifier.align(Alignment.TopStart).padding(8.dp).onGloballyPositioned {
                    // The grid numbers keep clear of this stack; nothing shown means nothing to keep clear of.
                    val b = it.boundsInRoot()
                    if (it.size.width ==
                        0
                    ) {
                        onPanelsMeasured(0, 0)
                    } else {
                        onPanelsMeasured((b.right + gap).toInt(), (b.bottom + gap).toInt())
                    }
                },
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Touching the position opens its formats (F-23).
                if (position != null) PositionReadout(position, Modifier.clickable(onClick = onOpenFormats))
                if (nav != null) NavPanel(nav)
                if (measure != null) MeasurePanel(measure, terrain)
            }
            if (search != null) {
                SearchPanel(
                    search,
                    onQuery,
                    onSelectHit,
                    onGoToHit,
                    onCloseSearch,
                    Modifier.align(Alignment.TopCenter).widthIn(max = CHOOSER_MAX_WIDTH).padding(8.dp),
                )
            } else if (formats != null) {
                FormatsPanel(
                    formats,
                    shownFormat,
                    onSelectFormat,
                    onCopyPosition,
                    onShowFormat,
                    onCloseFormats,
                    Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = CHOOSER_MAX_WIDTH)
                        .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = ABOVE_CREDIT),
                )
            } else if (symbols != null) {
                SymbolPanel(
                    symbols,
                    onSelectSymbol,
                    onGlyph,
                    onChooseSymbol,
                    onDeletePoint,
                    onCloseSymbols,
                    Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = CHOOSER_MAX_WIDTH)
                        .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = ABOVE_CREDIT),
                )
            } else if (menuItems != null) {
                MenuPanel(
                    menuItems,
                    menuSelected,
                    onChooseMenu,
                    onCloseMenu,
                    Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = CHOOSER_MAX_WIDTH)
                        .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = ABOVE_CREDIT),
                )
            } else if (chooser == null) {
                // Each touch button shows the gamepad button that does the same (F-05).
                Column(
                    Modifier.align(Alignment.BottomEnd).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    MapButton("A · " + stringResource(R.string.my_position), onRecenter)
                    // Navigation goes to what is under the crosshair (F-04): a search result, a point, any place.
                    val navLabel = if (nav == null) R.string.go_there else R.string.stop
                    MapButton("B · " + stringResource(navLabel), onToggleNav)
                    // The magnifier of F-21.
                    MapButton("X · \uD83D\uDD0E " + stringResource(R.string.search_button), onOpenSearch)
                    MapButton("Y · " + stringResource(R.string.maps_button), onOpenChooser)
                    // Every action, these four included (D-44).
                    MapButton("START · " + stringResource(R.string.menu_button), onOpenMenu)
                }
            } else {
                MapChooser(
                    maps,
                    chooser,
                    Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = CHOOSER_MAX_WIDTH)
                        .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = ABOVE_CREDIT),
                )
            }
        }
    }
}

private val CHOOSER_MAX_WIDTH = 520.dp

// Height of MapLibre's logo and credit button at the bottom-left, which the chooser must not cover.
private val ABOVE_CREDIT = 40.dp

/** A touch button on the map, labelled with the gamepad button that does the same (F-05). */
@Composable
private fun MapButton(
    label: String,
    onClick: () -> Unit,
) {
    BasicText(
        label,
        style = TextStyle(color = Color.White, fontSize = 14.sp),
        modifier =
            Modifier
                .background(Color(0xB3000000), RoundedCornerShape(6.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

/** Four short arms around an empty centre, dark with a light outline: visible on any map colour. */
@Composable
private fun Crosshair(modifier: Modifier) {
    Canvas(modifier.size(32.dp)) {
        val gap = 5.dp.toPx()
        val arm = size.minDimension / 2
        val arms =
            listOf(
                Offset(0f, -1f),
                Offset(0f, 1f),
                Offset(-1f, 0f),
                Offset(1f, 0f),
            )
        for ((color, width) in listOf(Color.White to 4.dp.toPx(), Color.Black to 1.5.dp.toPx())) {
            for (d in arms) {
                drawLine(color, center + d * gap, center + d * arm, width, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun PositionReadout(
    position: MapPosition,
    modifier: Modifier,
) {
    val style = TextStyle(color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 15.sp)
    Column(
        modifier
            .background(Color(0xB3000000), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        BasicText(position.full, style = style)
        if (position.short != null) BasicText(position.short, style = style)
        if (position.altitude != null) {
            BasicText(stringResource(R.string.altitude, position.altitude), style = style)
        }
    }
}
