package ostie.app

import ostie.core.module.BuiltinModules

/**
 * The menu, from top to bottom: every action of the app (D-44), so that arrows, confirm, close and
 * menu reach everything. A button that does one of these is only a shortcut.
 */
val MENU_ACTIONS =
    listOf(
        BuiltinModules.RECENTER,
        BuiltinModules.NAVIGATE,
        BuiltinModules.SEARCH,
        BuiltinModules.CHOOSE_MAP,
        BuiltinModules.GRID,
        BuiltinModules.EXPERT_MODE,
        BuiltinModules.DROP_POINT,
        BuiltinModules.POINT_SYMBOL,
        BuiltinModules.MEASURE,
        BuiltinModules.TRACK,
        BuiltinModules.POSITION_FORMATS,
    )
