package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.viewer.chrome.ui.tap.ReaderTapZoneSettings
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.updateEntry
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.list.ChipsRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.SliderRow
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The comic's Controls tab: what taps and gestures do in the reading mode in use, the actions a long tap offers and
 * the vertical chapter navigator.
 */
@Composable
internal fun ColumnScope.ControlsSettingsPage(screenModel: ReaderSettingsScreenModel) {
    val settings = screenModel.settings
    val effectiveReadingMode by screenModel.effectiveReadingMode.collectAsState()
    val strip = effectiveReadingMode.type == ReadingMode.ViewerType.Webtoon
    TapZones(
        zones = if (strip) settings.webtoonNavigationMode else settings.pagerNavigationMode,
        inversion = if (strip) settings.webtoonNavigationInverted else settings.pagerNavigationInverted,
    )
    RowGroup {
        if (strip) {
            row {
                BindingToggleRow(stringResource(platformPresentation.doubleTapZoomLabel), settings.webtoonDoubleTapZoom)
            }
            row {
                BindingToggleRow(
                    stringResource(MR.strings.pref_webtoon_disable_zoom_out),
                    settings.webtoonDisableZoomOut,
                )
            }
        } else {
            row { BindingToggleRow(stringResource(MR.strings.pref_navigate_pan), settings.navigateToPan) }
        }
        platformPresentation.pageActionsOnLongPressLabel?.let { label ->
            row { BindingToggleRow(stringResource(label), settings.readWithLongTap) }
        }
    }
    VerticalNavigatorSettings(screenModel)
}

@Composable
private fun TapZones(
    zones: ViewerSettingBinding<Int>,
    inversion: ViewerSettingBinding<MangaReaderSettings.TappingInvertMode>,
) {
    val scope = rememberCoroutineScope()
    val zonesState by zones.state.collectAsState()
    val inversionState by inversion.state.collectAsState()
    ReaderTapZoneSettings(
        zonesState.effectiveValue,
        { selected -> scope.launch { zones.updateEntry(selected) } },
        inversionState.effectiveValue.ordinal,
        { scope.launch { inversion.updateEntry(MangaReaderSettings.TappingInvertMode.entries[it]) } },
        zones.definition.profilePreference,
        inversion.definition.profilePreference,
    )
}

@Composable
private fun ColumnScope.VerticalNavigatorSettings(screenModel: ReaderSettingsScreenModel) {
    val settings = screenModel.settings
    val scope = rememberCoroutineScope()
    val verticalNavigatorModes by settings.verticalNavigator.state.collectAsState()
    ChipsRow(
        title = stringResource(MR.strings.pref_vertical_navigator),
        setting = settings.verticalNavigator.definition.profilePreference,
    ) {
        ReadingMode.entries.filter { it != ReadingMode.DEFAULT }.forEach { mode ->
            FilterChip(
                selected = verticalNavigatorModes.effectiveValue.contains(mode),
                onClick = {
                    val newModes = if (verticalNavigatorModes.effectiveValue.contains(mode)) {
                        verticalNavigatorModes.effectiveValue - mode
                    } else {
                        verticalNavigatorModes.effectiveValue + mode
                    }
                    scope.launch { settings.verticalNavigator.updateEntry(newModes) }
                },
                label = stringResource(mode.stringRes),
            )
        }
    }

    val verticalNavigatorHeight by settings.verticalNavigatorHeight.state.collectAsState()
    RowGroup {
        if (verticalNavigatorModes.effectiveValue.isNotEmpty()) {
            row {
                BindingToggleRow(
                    stringResource(MR.strings.pref_webtoon_vertical_navigator_on_left),
                    settings.verticalNavigatorOnLeft,
                )
            }
            row {
                SliderRow(
                    title = stringResource(MR.strings.pref_vertical_navigator_height),
                    value = verticalNavigatorHeight.effectiveValue,
                    valueRange = 65..100,
                    steps = 6,
                    onValueChange = { value -> scope.launch { settings.verticalNavigatorHeight.updateEntry(value) } },
                    setting = settings.verticalNavigatorHeight.definition.profilePreference,
                )
            }
        }
    }
}
