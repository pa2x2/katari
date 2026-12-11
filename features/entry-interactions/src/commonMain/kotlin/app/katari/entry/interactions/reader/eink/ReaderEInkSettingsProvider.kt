package app.katari.entry.interactions.reader.eink

import app.katari.entry.viewer.settings.shared.ReaderCapabilityId
import app.katari.entry.viewer.settings.shared.ReaderSettingsSection
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingAvailability
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingText
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingsProvider
import app.katari.entry.viewer.settings.shared.ReaderSharedTogglePreferenceBinding
import app.katari.entry.viewer.settings.shared.ReaderSharedToggleSetting
import app.katari.entry.viewer.settings.shared.StandardReaderCapabilities
import app.katari.entry.viewer.settings.shared.StandardReaderSharedSettingIds
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource

/**
 * The e-ink screen switch, shared by every reader that can refresh the panel as its pages turn, where the platform
 * runs on e-ink screens ([EInkPanel.offered]). It shows on the Readers page and in the readers, not on each reader's
 * own settings page: there is one switch and one way of refreshing for all of them.
 */
class ReaderEInkSettingsProvider(
    preferences: ReaderEInkPreferences,
    panel: EInkPanel,
    override val potentialCapabilities: Set<ReaderCapabilityId>,
) : ReaderSharedSettingsProvider {
    override val settings = listOfNotNull(
        ReaderSharedToggleSetting(
            id = StandardReaderSharedSettingIds.EInkScreen,
            title = ReaderSharedSettingText { context -> context.stringResource(MR.strings.pref_eink_screen) },
            summary = ReaderSharedSettingText { context ->
                context.stringResource(MR.strings.pref_eink_screen_summary)
            },
            section = ReaderSettingsSection.Screen,
            preferenceBinding = ReaderSharedTogglePreferenceBinding.Global(preferences.screen),
            requiredCapabilities = setOf(StandardReaderCapabilities.EInkRefresh),
            resolveAvailability = { ReaderSharedSettingAvailability.Available },
        ).takeIf { panel.offered },
    )
}
