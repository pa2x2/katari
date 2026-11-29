package app.katari.entry.viewer.settings.ui.binding

import androidx.compose.runtime.Composable
import app.katari.entry.viewer.settings.ViewerSettingBinding
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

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

/** What a viewer says once ⋮ › Reset has reset the settings for [scope], the open title, beside its Undo. */
@Composable
fun viewerSettingsResetMessage(scope: String?): String = if (scope != null) {
    stringResource(MR.strings.viewer_settings_reset_done, scope)
} else {
    stringResource(MR.strings.viewer_settings_reset_done_untitled)
}
