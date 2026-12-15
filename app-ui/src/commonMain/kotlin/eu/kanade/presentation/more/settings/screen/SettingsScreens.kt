package eu.kanade.presentation.more.settings.screen

import app.katari.ui.di.AppUiGraph
import eu.kanade.presentation.more.settings.screen.data.automatic.AutomaticBackupsScreen

/**
 * Every Settings screen this platform offers, the main list's and the viewers' own: what settings search finds, and
 * where the settings of a sync area are listed from, so a setting shows wherever its screen does.
 */
fun settingsScreens(graph: AppUiGraph): List<SearchableSettings> =
    (mainSettingsScreens() + viewerProviderSettingsScreens(graph.entryViewerSettingsFeature))
        .filter { it.isOffered(graph) }

private fun mainSettingsScreens() = listOf(
    SettingsGeneralScreen(),
    SettingsAppearanceScreen(),
    SettingsTouchpadScreen(),
    SettingsLibraryScreen(),
    SettingsLibraryUpdatesScreen(),
    SettingsReaderScreen(),
    SettingsPlayerScreen(),
    SettingsDownloadScreen(),
    SettingsTranslationScreen(),
    SettingsTtsScreen(),
    SettingsTextRecognitionScreen(),
    SettingsImageEnhancementScreen(),
    SettingsVideoEnhancementScreen(),
    SettingsBrowseScreen(),
    DuplicateDetectionSettingsScreen(),
    SettingsDataScreen(),
    AutomaticBackupsScreen(),
    SettingsNotificationsScreen(),
    SettingsSecurityScreen(),
    SettingsProfilesScreen(),
    SettingsAdvancedScreen(),
)
