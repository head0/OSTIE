package ostie.app

import androidx.annotation.StringRes
import ostie.core.grid.CoordinateFormat

/**
 * Settings (block I4): what has no other home. Each value stays where it was saved before: the theme and
 * over the lock screen in their small files, the grid in its file, the format in the preferences.
 */
data class AppSettings(
    val theme: Theme,
    val format: CoordinateFormat,
    val grid: Boolean,
    val overLock: Boolean,
)

/** One line of Settings, top to bottom. */
sealed interface SettingLine {
    data class ThemeLine(
        val theme: Theme,
    ) : SettingLine

    data class Format(
        val format: CoordinateFormat,
    ) : SettingLine

    data object Grid : SettingLine

    data object OverLock : SettingLine

    /** A page of text: what the volume keys do. There is nothing to choose. */
    data object VolumeKeys : SettingLine

    data object About : SettingLine
}

fun settingLines(): List<SettingLine> =
    Theme.entries.map(SettingLine::ThemeLine) +
        CoordinateFormat.entries.map(SettingLine::Format) +
        listOf(SettingLine.Grid, SettingLine.OverLock, SettingLine.VolumeKeys, SettingLine.About)

@StringRes
fun formatLabel(f: CoordinateFormat): Int =
    when (f) {
        CoordinateFormat.MGRS -> R.string.format_mgrs
        CoordinateFormat.DECIMAL -> R.string.format_decimal
        CoordinateFormat.DMS -> R.string.format_dms
    }

@StringRes
fun settingLabel(line: SettingLine): Int =
    when (line) {
        is SettingLine.ThemeLine -> line.theme.label
        is SettingLine.Format -> formatLabel(line.format)
        SettingLine.Grid -> R.string.menu_grid
        SettingLine.OverLock -> R.string.menu_lock_screen
        SettingLine.VolumeKeys -> R.string.volume_keys
        SettingLine.About -> R.string.about
    }
