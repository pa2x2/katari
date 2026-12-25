package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.duplicate.DuplicateTitleExclusionsScreen
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

class DuplicateDetectionSettingsScreen : SearchableSettings() {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_duplicate_detection

    @Composable
    override fun getPreferences(): List<Preference> {
        val navigator = LocalNavigator.currentOrThrow
        val duplicatePreferences = LocalAppUiGraph.current.duplicatePreferences

        return listOf(
            Preference.PreferenceItem.InfoPreference(
                title = stringResource(MR.strings.pref_duplicate_detection_info),
                showIcon = false,
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = duplicatePreferences.extendedDuplicateDetectionEnabled,
                title = stringResource(MR.strings.pref_duplicate_detection_compare_details),
                subtitle = stringResource(MR.strings.pref_duplicate_detection_compare_details_summary),
            ),
            Preference.PreferenceItem.TextPreference(
                title = stringResource(MR.strings.pref_duplicate_detection_title_exclusions),
                subtitle = stringResource(MR.strings.pref_duplicate_detection_title_exclusions_summary),
                storedPreference = duplicatePreferences.titleExclusionPatterns,
                opensPage = true,
                onClick = { navigator.push(DuplicateTitleExclusionsScreen()) },
            ),
        )
    }
}
