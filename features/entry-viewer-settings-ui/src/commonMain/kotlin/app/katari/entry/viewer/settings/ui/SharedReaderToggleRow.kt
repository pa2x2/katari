package app.katari.entry.viewer.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.ViewerSettingScope
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingAvailability
import app.katari.entry.viewer.settings.shared.ResolvedReaderSharedToggleSetting
import app.katari.entry.viewer.settings.updateEntry
import app.katari.presentation.kit.list.ToggleRow
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun SharedReaderToggleRow(
    setting: ResolvedReaderSharedToggleSetting,
    binding: ViewerSettingBinding<Boolean>,
    summary: String?,
) {
    val context = currentPlatformContext()
    val resolved by binding.state.collectAsState()
    val checked = resolved.effectiveValue
    val scope = rememberCoroutineScope()
    val availability = rememberReaderSharedSettingAvailability(setting)
    val enabled = availability == ReaderSharedSettingAvailability.Available
    val disabledAction = (availability as? ReaderSharedSettingAvailability.Disabled)?.action
    ToggleRow(
        title = setting.title.resolve(context),
        subtitle = when (availability) {
            is ReaderSharedSettingAvailability.Disabled -> listOfNotNull(
                availability.reason.resolve(context),
                availability.action?.label?.resolve(context),
            ).joinToString(separator = "\n")
            null,
            ReaderSharedSettingAvailability.Available,
            -> listOfNotNull(
                summary ?: setting.summary?.resolve(context),
                // The panel is one entry's, so a setting it can't keep for that entry alone says so
                stringResource(MR.strings.viewer_setting_for_all_reading)
                    .takeIf { binding.definition.scope == ViewerSettingScope.PROFILE_ONLY },
            ).joinToString(separator = "\n").ifEmpty { null }
        },
        checked = checked,
        enabled = enabled,
        onCheckedChange = { target ->
            scope.launch { binding.updateEntry(target) }
        },
        setting = binding.definition.profilePreference,
        onDisabledClick = disabledAction?.let { action ->
            { action.perform(context) }
        },
    )
}
