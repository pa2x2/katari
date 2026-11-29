package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.reader.settings.ReaderOrientation
import app.katari.entry.viewer.settings.ui.device.ViewerDeviceControls
import app.katari.entry.viewer.settings.updateEntry
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.list.ChipsRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.SliderRow
import app.katari.presentation.kit.window.currentWindowLayout
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

private val flashColors = listOf(
    MR.strings.pref_flash_style_black to MangaReaderSettings.FlashColor.BLACK,
    MR.strings.pref_flash_style_white to MangaReaderSettings.FlashColor.WHITE,
    MR.strings.pref_flash_style_white_black to MangaReaderSettings.FlashColor.WHITE_BLACK,
)

/**
 * The comic's Screen tab: the device around the pages, its rotation, bars, cutout and e-ink flashes, with the rows for
 * what [deviceControls] says the platform lacks left out. [hasDisplayCutout] is whether the reader's window has a
 * cutout pages can be drawn under.
 */
@Composable
internal fun ColumnScope.ScreenSettingsPage(
    screenModel: ReaderSettingsScreenModel,
    deviceControls: ViewerDeviceControls,
    hasDisplayCutout: Boolean,
) {
    val settings = screenModel.settings
    val scope = rememberCoroutineScope()
    if (deviceControls.screenOrientation) {
        val orientation by screenModel.orientationFlow.collectAsState()
        ChipsRow(
            title = stringResource(MR.strings.rotation_type),
            supportingText = stringResource(MR.strings.rotation_not_applied)
                .takeUnless { currentWindowLayout().honoursOrientationRequests },
            setting = settings.orientation.definition.profilePreference,
        ) {
            ReaderOrientation.entries.map {
                FilterChip(
                    selected = it == orientation,
                    onClick = { screenModel.onChangeOrientation(it) },
                    label = stringResource(it.stringRes),
                )
            }
        }
    }

    val flashPageState by settings.flashOnPageChange.state.collectAsState()
    val flashing = deviceControls.eInkFlashes && flashPageState.effectiveValue
    val flashMillis by settings.flashDurationMillis.state.collectAsState()
    val flashInterval by settings.flashPageInterval.state.collectAsState()
    val flashColor by settings.flashColor.state.collectAsState()
    RowGroup {
        row { BindingToggleRow(stringResource(MR.strings.pref_show_page_number), settings.showPageNumber) }
        if (deviceControls.systemBars) {
            row { BindingToggleRow(stringResource(MR.strings.pref_reader_show_status_bar), settings.showStatusBar) }
            row {
                BindingToggleRow(stringResource(MR.strings.pref_reader_show_navigation_bar), settings.showNavigationBar)
            }
        }
        if (hasDisplayCutout) {
            row { BindingToggleRow(stringResource(MR.strings.pref_cutout_short), settings.drawUnderCutout) }
        }
        row { BindingToggleRow(stringResource(MR.strings.pref_keep_screen_on), settings.keepScreenOn) }
        if (deviceControls.eInkFlashes) {
            row { BindingToggleRow(stringResource(MR.strings.pref_flash_page), settings.flashOnPageChange) }
        }
        if (flashing) {
            row {
                SliderRow(
                    value = flashMillis.effectiveValue / MangaReaderSettings.MILLI_CONVERSION,
                    valueRange = 1..15,
                    title = stringResource(MR.strings.pref_flash_duration),
                    valueText = stringResource(MR.strings.pref_flash_duration_summary, flashMillis.effectiveValue),
                    onValueChange = {
                        scope.launch {
                            settings.flashDurationMillis.updateEntry(it * MangaReaderSettings.MILLI_CONVERSION)
                        }
                    },
                    setting = settings.flashDurationMillis.definition.profilePreference,
                )
            }
            row {
                SliderRow(
                    value = flashInterval.effectiveValue,
                    valueRange = 1..10,
                    title = stringResource(MR.strings.pref_flash_page_interval),
                    valueText = pluralStringResource(
                        MR.plurals.pref_pages,
                        flashInterval.effectiveValue,
                        flashInterval.effectiveValue,
                    ),
                    onValueChange = { value -> scope.launch { settings.flashPageInterval.updateEntry(value) } },
                    setting = settings.flashPageInterval.definition.profilePreference,
                )
            }
        }
    }
    if (flashing) {
        ChipsRow(
            title = stringResource(MR.strings.pref_flash_with),
            setting = settings.flashColor.definition.profilePreference,
        ) {
            flashColors.forEach { (labelRes, value) ->
                FilterChip(
                    selected = flashColor.effectiveValue == value,
                    onClick = { scope.launch { settings.flashColor.updateEntry(value) } },
                    label = stringResource(labelRes),
                )
            }
        }
    }
}
