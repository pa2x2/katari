package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingToggleRow
import app.katari.entry.viewer.settings.ui.tap.ReaderTapZoneSettings
import app.katari.entry.viewer.settings.updateEntry
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupScope
import app.katari.presentation.kit.list.SliderRow
import app.katari.presentation.kit.list.ToggleRow
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The comic's Controls tab: what taps and gestures do in the reading mode in use, the actions a long tap offers and
 * the vertical chapter navigator. [sharedRows], the panel's own rows for the tab, end its group.
 */
@Composable
internal fun ColumnScope.ControlsSettingsPage(
    screenModel: ReaderSettingsScreenModel,
    sharedRows: RowGroupScope.() -> Unit,
) {
    val settings = screenModel.settings
    val effectiveReadingMode by screenModel.effectiveReadingMode.collectAsState()
    val strip = effectiveReadingMode.type == ReadingMode.ViewerType.Webtoon
    val navigatorModes by settings.verticalNavigator.state.collectAsState()
    val navigatorShown = effectiveReadingMode in navigatorModes.effectiveValue
    ReaderTapZoneSettings(
        zones = if (strip) settings.webtoonNavigationMode else settings.pagerNavigationMode,
        inversion = if (strip) settings.webtoonNavigationInverted else settings.pagerNavigationInverted,
        inversionValues = MangaReaderSettings.TappingInvertMode.entries,
        // As the viewers lay the zones out: a strip always scrolls down
        vertical = strip || effectiveReadingMode.direction == ReadingMode.Direction.Vertical,
    )
    RowGroup {
        if (strip) {
            row {
                ViewerSettingToggleRow(
                    stringResource(platformPresentation.doubleTapZoomLabel),
                    settings.webtoonDoubleTapZoom,
                )
            }
            row {
                ViewerSettingToggleRow(
                    stringResource(MR.strings.pref_webtoon_disable_zoom_out),
                    settings.webtoonDisableZoomOut,
                )
            }
        } else {
            row { ViewerSettingToggleRow(stringResource(MR.strings.pref_navigate_pan), settings.navigateToPan) }
        }
        platformPresentation.pageActionsOnLongPressLabel?.let { label ->
            row { ViewerSettingToggleRow(stringResource(label), settings.readWithLongTap) }
        }
        row { VerticalNavigatorRow(screenModel, effectiveReadingMode, navigatorModes.effectiveValue) }
        if (navigatorShown) {
            row {
                ViewerSettingToggleRow(
                    stringResource(MR.strings.vertical_navigator_on_left),
                    settings.verticalNavigatorOnLeft,
                )
            }
            row { VerticalNavigatorHeightRow(screenModel) }
        }
        sharedRows()
    }
}

/**
 * The vertical chapter navigator for the reading mode in use. Settings › Reader chooses it for each mode; here it is
 * one switch, since the panel is about one series read in one mode.
 */
@Composable
private fun VerticalNavigatorRow(
    screenModel: ReaderSettingsScreenModel,
    readingMode: ReadingMode,
    modes: Set<ReadingMode>,
) {
    val settings = screenModel.settings
    val scope = rememberCoroutineScope()
    ToggleRow(
        title = stringResource(MR.strings.pref_vertical_navigator_in_mode),
        subtitle = stringResource(
            MR.strings.pref_vertical_navigator_in_mode_summary,
            stringResource(readingMode.stringRes),
        ),
        checked = readingMode in modes,
        onCheckedChange = { show ->
            val newModes = if (show) modes + readingMode else modes - readingMode
            scope.launch { settings.verticalNavigator.updateEntry(newModes) }
        },
        setting = settings.verticalNavigator.definition.profilePreference,
    )
}

@Composable
private fun VerticalNavigatorHeightRow(screenModel: ReaderSettingsScreenModel) {
    val settings = screenModel.settings
    val scope = rememberCoroutineScope()
    val height by settings.verticalNavigatorHeight.state.collectAsState()
    SliderRow(
        title = stringResource(MR.strings.pref_vertical_navigator_height),
        value = height.effectiveValue,
        valueRange = 65..100,
        steps = 6,
        onValueChange = { value -> scope.launch { settings.verticalNavigatorHeight.updateEntry(value) } },
        setting = settings.verticalNavigatorHeight.definition.profilePreference,
    )
}
