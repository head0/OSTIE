package ostie.core.module

import ostie.core.Kinds

/**
 * Modules shipped with the app. The V0.1 ones are solo; the group ones are declared
 * to reserve their buttons, their logic arrives with their version.
 */
object BuiltinModules {
    /** V0.1: points of interest, notes, tracks, measures. */
    object Notebook : OstieModule {
        override val id = "notebook"
        override val objectKinds = setOf(Kinds.POI, Kinds.NOTE, Kinds.TRACK, Kinds.MEASURE)
        override val actions =
            listOf(
                Action(DROP_POINT, "Drop a point here", Button.VOLUME_UP),
                Action(TRACK, "Record my track, or stop"),
                Action(POINT_SYMBOL, "Drop a point with a symbol, or change the point under the crosshair"),
            )
    }

    /** V0.1: maps, compass, grid. */
    object Navigation : OstieModule {
        override val id = "navigation"
        override val actions =
            listOf(
                Action(NEXT_MAP, "Put the top map under the others, so the next one comes up", Button.VOLUME_DOWN),
                Action(RECENTER, "Back to my position", Button.A),
                Action(CHOOSE_MAP, "Choose a map", Button.Y),
                Action(SEARCH, "Search and go to", Button.X),
                Action(NAVIGATE, "Navigate to the crosshair, or stop", Button.B),
                Action(POSITION_FORMATS, "Position: formats and copy", Button.FN),
                Action(MEASURE, "Measure from the crosshair, or stop"),
                Action(GRID, "Show or hide the grid"),
                Action(THEME, "Day, night or red night theme"),
                Action(EXPERT_MODE, "Turn expert mode on or off"),
                Action(LOCK_SCREEN, "Expert: stay usable over the lock screen, or not"),
                // There are more actions than buttons: the others are in a menu.
                Action(MENU, "More actions", Button.HOME),
            )
    }

    /** V0.2: priority alert on every channel. */
    object Sos : OstieModule {
        override val id = "sos"
        override val eventTypes = setOf("sos.alert", "sos.cancel")
        override val actions = listOf(Action(SOS_TRIGGER, "SOS (long press)", Button.SOS))
        override val groupOnly = true
    }

    /** V0.2: members' positions. */
    object Positions : OstieModule {
        override val id = "positions"
        override val eventTypes = setOf("position.report")
        override val groupOnly = true
    }

    /** V0.4: voice. */
    object Ptt : OstieModule {
        override val id = "ptt"
        override val actions = listOf(Action(PTT_TALK, "Talk (hold)", Button.PTT))
        override val groupOnly = true
    }

    const val DROP_POINT = "notebook.drop-point"
    const val NEXT_MAP = "navigation.next-map"
    const val RECENTER = "navigation.recenter"
    const val CHOOSE_MAP = "navigation.choose-map"
    const val SEARCH = "navigation.search"
    const val NAVIGATE = "navigation.navigate"
    const val POSITION_FORMATS = "navigation.position-formats"
    const val MEASURE = "navigation.measure"
    const val MENU = "navigation.menu"
    const val GRID = "navigation.grid"
    const val THEME = "navigation.theme"
    const val EXPERT_MODE = "navigation.expert-mode"
    const val LOCK_SCREEN = "navigation.lock-screen"
    const val TRACK = "notebook.track"
    const val POINT_SYMBOL = "notebook.point-symbol"
    const val SOS_TRIGGER = "sos.trigger"
    const val PTT_TALK = "ptt.talk"

    fun registry(): ModuleRegistry =
        ModuleRegistry().apply {
            listOf(Notebook, Navigation, Sos, Positions, Ptt).forEach(::register)
        }
}
