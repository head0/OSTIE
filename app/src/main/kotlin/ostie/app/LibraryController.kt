package ostie.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ostie.core.MapObject
import ostie.core.ObjectId
import ostie.core.Session
import ostie.core.grid.LatLon

/** The screens of the short menu (block I2), each one step from the one it goes back to. */
sealed interface LibraryScreen {
    data object Menu : LibraryScreen

    data class Lists(
        val tab: LibraryTab,
    ) : LibraryScreen

    /** `back` is the list it was opened from; `null` when it came from the wheel, and Back closes it. */
    data class Sheet(
        val id: ObjectId,
        val tab: LibraryTab,
        val back: Lists?,
    ) : LibraryScreen

    data class Rename(
        val sheet: Sheet,
        val text: String,
    ) : LibraryScreen

    /** The question before deleting: line 0 is Cancel, line 1 Delete. */
    data class Confirm(
        val sheet: Sheet,
    ) : LibraryScreen

    /** The Map panel (block I3): the view, the photo's percent, grid, relief, contours. */
    data object Layers : LibraryScreen
}

/**
 * The short menu, the lists of my points and tracks and the sheet of each (block I2, D-64 point 8).
 * Works by touch and with keys only (F-05): arrows walk the lines, left and right the tabs, A does,
 * X opens or closes the eye of a line, B goes back one screen. What it does to the map, MainActivity
 * does through [Host].
 */
class LibraryController(
    private val session: () -> Session,
    private val host: Host,
) {
    interface Host {
        fun crosshair(): LatLon?

        /** Magnetic bearing, in degrees. */
        fun bearing(
            from: LatLon,
            to: LatLon,
        ): Double

        fun openMaps()

        fun openAllActions()

        fun goThere(place: LatLon)

        fun seeOnMap(places: List<LatLon>)

        fun changeSymbol(point: MapObject)

        fun copy(place: LatLon)

        fun rename(
            o: MapObject,
            name: String,
        )

        fun delete(o: MapObject)

        /** The eye of an object changed: draw the map again. */
        fun hiddenChanged()

        /** What the Map panel shows, and a change made in it. */
        fun layers(): MapLayers

        fun setLayers(l: MapLayers)

        /** *Keep this area offline*: cut what the screen shows out of a source. */
        fun keepArea()
    }

    var screen by mutableStateOf<LibraryScreen?>(null)
        private set
    var selected by mutableStateOf(0)
        private set

    /**
     * The objects whose eye is closed. Kept in memory only, until Hugo says whether it is stored
     * (open question in the pull request of block I2): after a restart everything shows again.
     */
    var hidden by mutableStateOf(emptySet<ObjectId>())
        private set

    fun openMenu(line: Int = 0) = show(LibraryScreen.Menu, line)

    /** The Map panel, on the view in use. */
    fun openLayers() =
        show(
            LibraryScreen.Layers,
            layerLines(host.layers()).indexOf(LayerLine.View(host.layers().view)).coerceAtLeast(0),
        )

    // The settings behind the Map panel are files, not Compose state: this redraws it after a change.
    private var changes by mutableStateOf(0)

    fun layers(): MapLayers = changes.let { host.layers() }

    private fun setLayers(l: MapLayers) {
        host.setLayers(l)
        changes++
    }

    /** The sheet of a point, from the wheel: Back closes it. */
    fun openSheet(point: MapObject) = show(LibraryScreen.Sheet(point.id, LibraryTab.POINTS, back = null))

    fun close() {
        screen = null
    }

    fun objectOf(id: ObjectId): MapObject? = session().state().objects[id]

    fun items(tab: LibraryTab): List<LibraryItem> {
        val from = host.crosshair() ?: return emptyList()
        return libraryItems(session().state().objects.values, tab, from, host::bearing, hidden)
    }

    fun actions(o: MapObject): List<SheetAction> =
        sheetActions(
            if (o.kind ==
                LibraryTab.TRACKS.kind
            ) {
                LibraryTab.TRACKS
            } else {
                LibraryTab.POINTS
            },
            session().mayDecide(o.id),
        )

    /** Touching a line: it is selected, then done. */
    fun choose(index: Int) {
        selected = index
        confirm()
    }

    fun setTab(tab: LibraryTab) = show(LibraryScreen.Lists(tab))

    fun setName(text: String) {
        val s = screen as? LibraryScreen.Rename ?: return
        screen = s.copy(text = text)
    }

    /** The eye of a line of the list: `index` past the objects is *Hide all* or *Show all*. */
    fun eye(index: Int) {
        val s = screen as? LibraryScreen.Lists ?: return
        val items = items(s.tab)
        selected = index
        hidden =
            when {
                index < items.size -> toggled(hidden, items[index].id)
                items.any { it.shown } -> hidden + items.map { it.id }
                else -> hidden - items.map { it.id }.toSet()
            }
        host.hiddenChanged()
    }

    fun back() {
        when (val s = screen) {
            null -> Unit
            LibraryScreen.Menu -> close()
            is LibraryScreen.Lists -> show(LibraryScreen.Menu, ShortMenuLine.MY_THINGS.ordinal)
            is LibraryScreen.Sheet -> backFrom(s)
            is LibraryScreen.Rename -> showSheet(s.sheet, SheetAction.RENAME)
            is LibraryScreen.Confirm -> showSheet(s.sheet, SheetAction.DELETE)
            LibraryScreen.Layers -> close()
        }
    }

    fun confirm() {
        when (val s = screen) {
            null -> Unit
            LibraryScreen.Menu ->
                when (ShortMenuLine.entries.getOrNull(selected)) {
                    ShortMenuLine.MY_THINGS -> show(LibraryScreen.Lists(LibraryTab.POINTS))
                    ShortMenuLine.MY_MAPS -> host.openMaps()
                    ShortMenuLine.ALL_ACTIONS -> host.openAllActions()
                    null -> Unit
                }
            is LibraryScreen.Lists -> {
                val items = items(s.tab)
                if (selected < items.size) {
                    show(LibraryScreen.Sheet(items[selected].id, s.tab, back = s))
                } else if (items.isNotEmpty()) {
                    eye(selected)
                }
            }
            is LibraryScreen.Sheet -> act(s)
            is LibraryScreen.Rename -> {
                val o = objectOf(s.sheet.id) ?: return back()
                val name = s.text.trim()
                if (name.isEmpty()) return
                host.rename(o, name)
                showSheet(s.sheet, SheetAction.RENAME)
            }
            LibraryScreen.Layers -> {
                val l = host.layers()
                when (val line = layerLines(l).getOrNull(selected)) {
                    is LayerLine.View -> setLayers(l.copy(view = line.mode))
                    // A press goes up by 10 %, and from the top back to the bottom.
                    LayerLine.Alpha ->
                        setLayers(
                            l.copy(
                                alpha =
                                    if (l.alpha >=
                                        ALPHA_MAX
                                    ) {
                                        ALPHA_STEP
                                    } else {
                                        l.alpha + ALPHA_STEP
                                    },
                            ),
                        )
                    LayerLine.Grid -> setLayers(l.copy(grid = !l.grid))
                    LayerLine.Relief -> setLayers(l.copy(relief = !l.relief))
                    LayerLine.Contours -> setLayers(l.copy(contours = !l.contours))
                    LayerLine.KeepArea -> host.keepArea()
                    LayerLine.AllMyMaps -> host.openMaps()
                    null -> Unit
                }
            }
            is LibraryScreen.Confirm -> {
                if (selected == 0) return back()
                objectOf(s.sheet.id)?.let(host::delete)
                hidden = hidden - s.sheet.id
                backFrom(s.sheet)
            }
        }
    }

    /** Returns `false` for a key it leaves to the views: the letters typed in Rename. */
    fun handleKey(keyCode: Int): Boolean {
        val s = screen ?: return false
        val key = listKey(keyCode) ?: return false
        if (s is LibraryScreen.Rename &&
            key !is ListKey.Confirm &&
            key !is ListKey.Back &&
            key !is ListKey.Close
        ) {
            return true
        }
        when (key) {
            is ListKey.Move -> selected = (selected + key.by).coerceIn(0, (rows(s) - 1).coerceAtLeast(0))
            is ListKey.Tab ->
                when (s) {
                    is LibraryScreen.Lists ->
                        setTab(
                            LibraryTab.entries[(s.tab.ordinal + key.by).mod(LibraryTab.entries.size)],
                        )
                    is LibraryScreen.Confirm -> selected = (selected + key.by).coerceIn(0, 1)
                    LibraryScreen.Layers -> alpha(key.by)
                    else -> Unit
                }
            ListKey.Confirm -> confirm()
            ListKey.Eye -> eye(selected)
            ListKey.Back -> back()
            ListKey.Close -> close()
        }
        return true
    }

    private fun act(s: LibraryScreen.Sheet) {
        val o = objectOf(s.id) ?: return back()
        val places = placesOf(o)
        when (actions(o).getOrNull(selected)) {
            SheetAction.GO_THERE ->
                places.firstOrNull()?.let {
                    close()
                    host.goThere(it)
                }
            SheetAction.SEE_ON_MAP ->
                if (places.isNotEmpty()) {
                    close()
                    host.seeOnMap(places)
                }
            SheetAction.SYMBOL -> {
                close()
                host.changeSymbol(o)
            }
            SheetAction.RENAME -> show(LibraryScreen.Rename(s, o.name.orEmpty()))
            SheetAction.COPY_POSITION -> places.firstOrNull()?.let(host::copy)
            SheetAction.ON_MAP -> {
                hidden = toggled(hidden, o.id)
                host.hiddenChanged()
            }
            SheetAction.DELETE -> show(LibraryScreen.Confirm(s))
            null -> Unit
        }
    }

    private fun backFrom(sheet: LibraryScreen.Sheet) {
        val list = sheet.back ?: return close()
        show(list, items(list.tab).indexOfFirst { it.id == sheet.id }.coerceAtLeast(0))
    }

    private fun showSheet(
        sheet: LibraryScreen.Sheet,
        line: SheetAction,
    ) {
        val o = objectOf(sheet.id) ?: return backFrom(sheet)
        show(sheet, actions(o).indexOf(line).coerceAtLeast(0))
    }

    private fun show(
        to: LibraryScreen,
        line: Int = 0,
    ) {
        screen = to
        selected = line
    }

    /** How many lines the arrows walk on this screen. */
    private fun rows(s: LibraryScreen): Int =
        when (s) {
            LibraryScreen.Menu -> ShortMenuLine.entries.size
            is LibraryScreen.Lists -> items(s.tab).size.let { if (it == 0) 0 else it + 1 }
            is LibraryScreen.Sheet -> objectOf(s.id)?.let { actions(it).size } ?: 0
            is LibraryScreen.Rename -> 0
            is LibraryScreen.Confirm -> 2
            LibraryScreen.Layers -> layerLines(host.layers()).size
        }

    /** Left and right on the photo's percent, or its − and + buttons: by 10 %, from 10 % to 90 %. */
    fun alpha(
        by: Int,
        line: Int = selected,
    ) {
        selected = line
        val l = host.layers()
        if (layerLines(l).getOrNull(selected) != LayerLine.Alpha) return
        setLayers(l.copy(alpha = (l.alpha + by * ALPHA_STEP).coerceIn(ALPHA_STEP, ALPHA_MAX)))
    }

    private companion object {
        const val ALPHA_STEP = 10
        const val ALPHA_MAX = 90
    }

    private fun toggled(
        set: Set<ObjectId>,
        id: ObjectId,
    ) = if (id in set) set - id else set + id
}
