package app.katari.entry.viewer.settings.ui.binding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.viewer.settings.ResolvedViewerSetting
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.updateEntry
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.list.ChipsRow
import app.katari.presentation.kit.list.ToggleRow
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A switch for [binding] in a viewer's settings, where a change is the open entry's own value. [preview] shows what it
 * makes at the row's end, as in [ToggleRow].
 */
@Composable
fun ViewerSettingToggleRow(
    title: String,
    binding: ViewerSettingBinding<Boolean>,
    subtitle: String? = null,
    enabled: Boolean = true,
    preview: (@Composable () -> Unit)? = null,
) {
    val state by binding.state.collectAsState()
    val scope = rememberCoroutineScope()
    ToggleRow(
        title = title,
        subtitle = subtitle,
        checked = state.effectiveValue,
        enabled = enabled,
        onCheckedChange = { scope.launch { binding.updateEntry(it) } },
        setting = binding.definition.profilePreference,
        preview = preview,
    )
}

/**
 * Chips for [values] of [binding] in a viewer's settings, where a pick is the open entry's own value. The chip of the
 * value without one is tagged "default". A value [enabled] turns down can't be picked, such as a filter this device
 * can't run, which [supportingText] then explains.
 */
@Composable
fun <T> ViewerSettingChipsRow(
    title: String,
    binding: ViewerSettingBinding<T>,
    values: List<T>,
    label: @Composable (T) -> String,
    supportingText: String? = null,
    enabled: (T) -> Boolean = { true },
) {
    val state by binding.state.collectAsState()
    val scope = rememberCoroutineScope()
    ChipsRow(title = title, supportingText = supportingText, setting = binding.definition.profilePreference) {
        values.forEach { value ->
            FilterChip(
                label = label(value),
                selected = state.effectiveValue == value,
                onClick = { scope.launch { binding.updateEntry(value) } },
                enabled = enabled(value),
                tag = state.defaultTag(value),
            )
        }
    }
}

/** "default" for the chip of [value] when it is the value without the entry's own, which the row's reset returns to. */
@Composable
fun <T> ResolvedViewerSetting<T>.defaultTag(value: T): String? =
    if (value == profileDefault) stringResource(MR.strings.viewer_setting_default_tag) else null
