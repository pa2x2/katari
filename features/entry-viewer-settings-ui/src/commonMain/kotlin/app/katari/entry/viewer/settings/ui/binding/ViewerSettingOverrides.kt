package app.katari.entry.viewer.settings.ui.binding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.ViewerSettingSource
import app.katari.presentation.kit.list.SettingOverrides
import tachiyomi.core.common.preference.Preference

/**
 * The [SettingOverrides] of a viewer's [bindings]: a row's setting is overridden while the open entry has a value of its
 * own for it, and its reset drops that value, returning to the source's suggestion where there is one.
 */
@Composable
fun rememberViewerSettingOverrides(bindings: Collection<ViewerSettingBinding<*>>): SettingOverrides =
    remember(bindings) { ViewerSettingOverrides(bindings) }

private class ViewerSettingOverrides(bindings: Collection<ViewerSettingBinding<*>>) : SettingOverrides {
    // By key, since a row is given the setting's preference, which each read may hand out anew
    private val bindings = bindings.associateBy { it.definition.profilePreference.key() }

    @Composable
    override fun isOverridden(setting: Preference<*>): Boolean {
        val binding = bindings[setting.key()] ?: return false
        return binding.state.collectAsState().value.source == ViewerSettingSource.ENTRY
    }

    override suspend fun reset(setting: Preference<*>) {
        bindings[setting.key()]?.clearEntryOverride()
    }

    @Composable
    override fun resetsToSuggestion(setting: Preference<*>): Boolean {
        val binding = bindings[setting.key()] ?: return false
        return binding.state.collectAsState().value.suggestedValue != null
    }
}
