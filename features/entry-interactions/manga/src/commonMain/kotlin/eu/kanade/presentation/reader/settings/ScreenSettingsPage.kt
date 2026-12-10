package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.entry.interactions.reader.settings.ReaderOrientation
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingToggleRow
import app.katari.entry.viewer.settings.ui.binding.defaultTag
import app.katari.entry.viewer.settings.ui.device.ViewerDeviceControls
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.list.ChipsRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupScope
import app.katari.presentation.kit.window.currentWindowLayout
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The comic's Screen tab: the device around the pages, its rotation, bars and cutout, with the rows for what
 * [deviceControls] says the platform lacks left out. [hasDisplayCutout] is whether the reader's window has a cutout
 * pages can be drawn under. [sharedRows], the readers' shared settings for the tab, end its group.
 */
@Composable
internal fun ColumnScope.ScreenSettingsPage(
    screenModel: ReaderSettingsScreenModel,
    deviceControls: ViewerDeviceControls,
    hasDisplayCutout: Boolean,
    sharedRows: RowGroupScope.() -> Unit,
) {
    val settings = screenModel.settings
    if (deviceControls.screenOrientation) {
        val orientation by settings.orientation.state.collectAsState()
        ChipsRow(
            title = stringResource(MR.strings.rotation_type),
            supportingText = stringResource(MR.strings.rotation_not_applied)
                .takeUnless { currentWindowLayout().honoursOrientationRequests },
            setting = settings.orientation.definition.profilePreference,
        ) {
            ReaderOrientation.choices.forEach {
                FilterChip(
                    selected = it.flagValue == orientation.effectiveValue,
                    onClick = { screenModel.onChangeOrientation(it) },
                    label = stringResource(it.stringRes),
                    tag = orientation.defaultTag(it.flagValue),
                )
            }
        }
    }

    RowGroup {
        row { ViewerSettingToggleRow(stringResource(MR.strings.pref_show_page_number), settings.showPageNumber) }
        if (deviceControls.systemBars) {
            row {
                ViewerSettingToggleRow(stringResource(MR.strings.pref_reader_show_status_bar), settings.showStatusBar)
            }
            row {
                ViewerSettingToggleRow(
                    stringResource(MR.strings.pref_reader_show_navigation_bar),
                    settings.showNavigationBar,
                )
            }
        }
        if (hasDisplayCutout) {
            row { ViewerSettingToggleRow(stringResource(MR.strings.pref_cutout_short), settings.drawUnderCutout) }
        }
        row { ViewerSettingToggleRow(stringResource(MR.strings.pref_keep_screen_on), settings.keepScreenOn) }
        sharedRows()
    }
}
