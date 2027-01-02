package eu.kanade.presentation.reader.settings

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.viewer.settings.shared.ReaderSettingsSection
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingsRegistry
import app.katari.entry.viewer.settings.shared.StandardReaderSharedSettingIds
import app.katari.entry.viewer.settings.ui.ReaderSettingsPanel
import app.katari.entry.viewer.settings.ui.ReaderSharedSettingDetails
import app.katari.entry.viewer.settings.ui.device.ViewerDeviceControls
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

private val sections = setOf(
    ReaderSettingsSection.Reading,
    ReaderSettingsSection.Appearance,
    ReaderSettingsSection.Controls,
    ReaderSettingsSection.Screen,
)

/**
 * The comic reader's settings for [title]; the page stays bright so a change of background, scale or crop shows. They
 * open at [initialSection], such as Reading for the reading mode button, and otherwise where they were last.
 */
@Composable
internal fun MangaReaderSettingsPanel(
    visible: Boolean,
    initialSection: ReaderSettingsSection?,
    /** Whether the Appearance tab scrolls to its image enhancement, as the reader bar's upscaling button asks. */
    showsImageEnhancement: Boolean,
    title: String?,
    onDismissRequest: () -> Unit,
    onOpenDefaultSettings: () -> Unit,
    onArrangeTools: () -> Unit,
    onShowMenus: () -> Unit,
    onHideMenus: () -> Unit,
    screenModel: ReaderSettingsScreenModel,
    sharedSettingsRegistry: ReaderSharedSettingsRegistry,
    /** Which of the device's controls get rows; those the platform lacks are left out. */
    deviceControls: ViewerDeviceControls,
    /** Whether the reader's window has a display cutout that pages can be drawn under, which offers that setting. */
    hasDisplayCutout: Boolean,
    eInkRefreshRows: List<@Composable () -> Unit>,
) {
    ReaderSettingsPanel(
        visible = visible,
        scope = title,
        sharedSettingsRegistry = sharedSettingsRegistry,
        settingsSurfaceId = MangaReaderSettings.PROVIDER_ID,
        capabilities = MangaReaderSettings.READER_CAPABILITIES,
        settingBindings = screenModel.settings.entryBindings,
        sharedSettingBindings = screenModel.settings.sharedSettings,
        sharedSettingDetails = mapOf(
            StandardReaderSharedSettingIds.EInkScreen to ReaderSharedSettingDetails(rows = eInkRefreshRows),
        ),
        sections = sections,
        initialSection = initialSection,
        onDismissRequest = {
            onDismissRequest()
            onShowMenus()
        },
        onOpenDefaultSettings = {
            onDismissRequest()
            onShowMenus()
            onOpenDefaultSettings()
        },
        onArrangeTools = {
            onDismissRequest()
            onShowMenus()
            onArrangeTools()
        },
        arrangeToolsReach = stringResource(MR.strings.viewer_setting_for_every_manga),
        onSectionShown = { section ->
            // The colour filters show on the whole page, without the bars over it
            if (section == ReaderSettingsSection.Appearance) onHideMenus() else onShowMenus()
        },
    ) { section, sharedRows ->
        when (section) {
            ReaderSettingsSection.Reading -> ReadingSettingsPage(screenModel, sharedRows)
            ReaderSettingsSection.Appearance -> AppearanceSettingsPage(
                screenModel,
                deviceControls,
                showsImageEnhancement,
            )
            ReaderSettingsSection.Controls -> ControlsSettingsPage(
                screenModel,
                deviceControls,
                sharedRows,
            )
            ReaderSettingsSection.Screen -> ScreenSettingsPage(
                screenModel,
                deviceControls,
                hasDisplayCutout,
                sharedRows,
            )
            ReaderSettingsSection.Text, ReaderSettingsSection.Translation -> Unit
        }
    }
}
