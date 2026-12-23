package eu.kanade.presentation.more.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.control.Stepper
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SliderRow
import eu.kanade.presentation.more.settings.widget.EditTextPreferenceWidget
import eu.kanade.presentation.more.settings.widget.InfoWidget
import eu.kanade.presentation.more.settings.widget.ListPreferenceWidget
import eu.kanade.presentation.more.settings.widget.MultiSelectListPreferenceWidget
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.more.settings.widget.preferenceHighlight
import kotlinx.coroutines.launch
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.core.common.preference.Preference as PreferenceData

/** The request to point out the preference being composed, or null when it isn't the one asked for. */
val LocalPreferenceHighlight = compositionLocalOf<SettingsHighlight?> { null }

/** Whether the preference being composed can be used, and else its widget dims it. */
internal val LocalPreferenceEnabled = compositionLocalOf(structuralEqualityPolicy()) { true }

/** The setting the preference being composed stores, whose mark its widget shows after its title. */
internal val LocalPreferenceSetting = compositionLocalOf<PreferenceData<*>?> { null }

@Composable
fun StatusWrapper(
    item: Preference.PreferenceItem<*, *>,
    highlight: SettingsHighlight?,
    groupPosition: RowGroupPosition?,
    setting: PreferenceData<*>?,
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    val visible = item.visible
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        content = {
            CompositionLocalProvider(
                LocalPreferenceHighlight provides highlight?.takeIf { it.title == item.title },
                LocalPreferenceSetting provides setting,
                LocalPreferenceEnabled provides enabled,
            ) {
                // Inside the visibility animation, so a hidden row takes its card slice and divider with it.
                if (groupPosition != null) RowGroupItem(groupPosition, content = content) else content()
            }
        },
    )
}

@Composable
internal fun PreferenceItem(
    item: Preference.PreferenceItem<*, *>,
    highlight: SettingsHighlight?,
    showProfileChip: Boolean,
    groupPosition: RowGroupPosition?,
    enabled: Boolean = true,
) {
    val scope = rememberCoroutineScope()
    StatusWrapper(
        item = item,
        highlight = highlight,
        groupPosition = groupPosition,
        setting = item.storedPreference,
        enabled = enabled,
    ) {
        when (item) {
            is Preference.PreferenceItem.SwitchPreference -> {
                val value by item.preference.collectAsState()
                SwitchPreferenceWidget(
                    title = item.title,
                    subtitle = item.subtitle,
                    icon = item.icon,
                    isProfileSpecific = showProfileChip,
                    checked = value,
                    enabled = item.isInteractive,
                    onDisabledClick = item.onDisabledClick,
                    preview = item.preview,
                    onCheckedChanged = { newValue ->
                        scope.launch {
                            if (item.onValueChanged(newValue)) {
                                item.preference.set(newValue)
                            }
                        }
                    },
                )
            }
            is Preference.PreferenceItem.SliderPreference -> {
                val value by item.preference.collectAsState()
                SliderRow(
                    title = item.title,
                    value = value,
                    valueRange = item.valueRange,
                    onValueChange = { newValue ->
                        scope.launch {
                            if (item.onValueChanged(newValue)) {
                                item.preference.set(newValue)
                            }
                        }
                    },
                    modifier = Modifier.preferenceHighlight(),
                    subtitle = item.subtitle,
                    valueText = item.valueText(value),
                    steps = item.steps,
                    enabled = enabled,
                    setting = item.storedPreference,
                )
            }
            is Preference.PreferenceItem.StepperPreference -> {
                val value by item.preference.collectAsState()
                TextPreferenceWidget(
                    title = item.title,
                    subtitle = item.subtitle,
                    isProfileSpecific = showProfileChip,
                    widget = {
                        Stepper(
                            value = value,
                            valueRange = item.valueRange,
                            step = item.step,
                            kind = item.kind,
                            valueFormatter = item.valueFormatter,
                            inputSuffix = item.inputSuffix,
                            decreaseContentDescription = item.decreaseContentDescription,
                            increaseContentDescription = item.increaseContentDescription,
                            editContentDescription = item.editContentDescription,
                            onValueChange = { target ->
                                scope.launch {
                                    if (item.onValueChanged(target)) item.preference.set(target)
                                }
                            },
                        )
                    },
                )
            }
            is Preference.PreferenceItem.ListPreference<*> -> {
                val value by item.preference.collectAsState()
                ListPreferenceWidget(
                    value = value,
                    title = item.title,
                    subtitle = item.internalSubtitleProvider(value, item.entries),
                    icon = item.icon,
                    isProfileSpecific = showProfileChip,
                    entries = item.entries,
                    entryEnabled = { item.internalEntryEnabled(it!!) },
                    typedEntry = item.internalTypedEntry,
                    onValueChange = { newValue ->
                        scope.launch {
                            if (item.internalOnValueChanged(newValue!!)) {
                                item.internalSet(newValue)
                            }
                        }
                    },
                )
            }
            is Preference.PreferenceItem.BasicListPreference -> {
                ListPreferenceWidget(
                    value = item.value,
                    title = item.title,
                    subtitle = item.subtitleProvider(item.value, item.entries),
                    icon = item.icon,
                    isProfileSpecific = showProfileChip,
                    entries = item.entries,
                    entryEnabled = item.entryEnabledProvider,
                    onValueChange = { scope.launch { item.onValueChanged(it) } },
                )
            }
            is Preference.PreferenceItem.MultiSelectListPreference<*> -> {
                val values by item.preference.collectAsState()
                MultiSelectListPreferenceWidget(
                    values = values,
                    title = item.title,
                    subtitle = item.internalSubtitleProvider(values, item.entries),
                    icon = item.icon,
                    isProfileSpecific = showProfileChip,
                    entries = item.entries,
                    onValuesChange = { newValues ->
                        scope.launch {
                            if (item.internalOnValueChanged(newValues)) {
                                item.internalSet(newValues)
                            }
                        }
                    },
                )
            }
            is Preference.PreferenceItem.TextPreference -> {
                TextPreferenceWidget(
                    title = item.title,
                    subtitle = item.subtitle,
                    icon = item.icon,
                    isProfileSpecific = showProfileChip,
                    widget = item.widget,
                    opensPage = item.opensPage,
                    onPreferenceClick = item.onClick,
                )
            }
            is Preference.PreferenceItem.EditTextPreference -> {
                val values by item.preference.collectAsState()
                EditTextPreferenceWidget(
                    title = item.title,
                    subtitle = item.subtitle,
                    icon = item.icon,
                    isProfileSpecific = showProfileChip,
                    value = values,
                    onConfirm = {
                        val accepted = item.onValueChanged(it)
                        if (accepted) item.preference.set(it)
                        accepted
                    },
                )
            }
            is Preference.PreferenceItem.InfoPreference -> {
                InfoWidget(
                    text = item.title,
                    showIcon = item.showIcon,
                )
            }
            is Preference.PreferenceItem.CustomPreference -> {
                // Pointed out as a whole, so the widgets inside, which could point themselves out, don't do it again
                Box(Modifier.preferenceHighlight()) {
                    CompositionLocalProvider(LocalPreferenceHighlight provides null, content = item.content)
                }
            }
        }
    }
}
