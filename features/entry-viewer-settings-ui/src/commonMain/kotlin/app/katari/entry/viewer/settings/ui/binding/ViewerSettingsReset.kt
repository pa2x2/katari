package app.katari.entry.viewer.settings.ui.binding

import app.katari.entry.viewer.settings.ViewerSettingBinding
import tachiyomi.i18n.*

/**
 * Drops the open entry's own values of [bindings], so the profile's apply again, and returns what puts them back, for
 * the Undo a viewer's ⋮ › Reset offers.
 */
suspend fun clearEntryOverrides(bindings: Collection<ViewerSettingBinding<*>>): suspend () -> Unit {
    val restores = bindings.mapNotNull { it.clearRestorably() }
    return { restores.forEach { it() } }
}

private suspend fun <T> ViewerSettingBinding<T>.clearRestorably(): (suspend () -> Unit)? {
    val own = state.value.entryOverride ?: return null
    clearEntryOverride()
    return { setEntryOverride(own) }
}
