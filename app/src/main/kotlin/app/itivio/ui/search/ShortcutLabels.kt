package app.itivio.ui.search

import app.itivio.R
import app.itivio.domain.Shortcut

fun Shortcut.setLabelRes(): Int = when (this) {
    Shortcut.HOME -> R.string.shortcut_set_home
    Shortcut.WORK -> R.string.shortcut_set_work
}

fun Shortcut.iconRes(): Int = when (this) {
    Shortcut.HOME -> R.drawable.ic_home
    Shortcut.WORK -> R.drawable.ic_work
}

fun Shortcut.labelRes(): Int = when (this) {
    Shortcut.HOME -> R.string.shortcut_home
    Shortcut.WORK -> R.string.shortcut_work
}

internal fun Shortcut.setRes(): Int = when (this) {
    Shortcut.HOME -> R.string.place_set_home
    Shortcut.WORK -> R.string.place_set_work
}

internal fun Shortcut.removeRes(): Int = when (this) {
    Shortcut.HOME -> R.string.place_remove_home
    Shortcut.WORK -> R.string.place_remove_work
}
