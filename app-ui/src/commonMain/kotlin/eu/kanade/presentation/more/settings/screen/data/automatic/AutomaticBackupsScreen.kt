package eu.kanade.presentation.more.settings.screen.data.automatic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.ui.di.AppUiGraph
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.PreferenceScaffold
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.screen.data.contents.automaticContentsSummary
import eu.kanade.presentation.more.settings.screen.data.contents.backupProfiles
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationRow
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationScreen
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationState
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationsViewModel
import eu.kanade.presentation.util.LocalBackPress
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** How often automatic backups run, where each one goes (D007, D016) and what they hold (D010). */
class AutomaticBackupsScreen : SearchableSettings() {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_automatic_backups

    override fun isOffered(graph: AppUiGraph): Boolean = graph.backupCreateSchedule.isAutomaticBackupOffered

    /** What settings search finds here; the page also lists the destinations, which [Content] adds. */
    @Composable
    override fun getPreferences(): List<Preference> = preferences(destinations = null, setAutomatic = { _, _ -> })

    @Composable
    override fun Content() {
        val model = metroViewModel<BackupDestinationsViewModel>()
        val states by model.states.collectAsState()
        PreferenceScaffold(
            titleRes = getTitleRes(),
            onBackPressed = LocalBackPress.current,
            itemsProvider = { preferences(destinations = states, setAutomatic = model::setAutomatic) },
        )
    }

    @Composable
    private fun preferences(
        destinations: List<BackupDestinationState>?,
        setAutomatic: (destinationId: String, automatic: Boolean) -> Unit,
    ): List<Preference> {
        val graph = LocalAppUiGraph.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val preferences = remember(graph) { graph.backupPreferences }
        val schedule = remember(graph) { graph.backupCreateSchedule }
        val contents by preferences.automaticContents.collectAsState()
        val profiles = remember(graph) { backupProfiles(graph.profileManager) }

        return listOfNotNull(
            Preference.PreferenceItem.ListPreference(
                preference = preferences.backupInterval,
                entries = backupIntervalEntries(),
                title = stringResource(MR.strings.pref_backup_how_often),
                onValueChanged = {
                    scope.launchNonCancellable { schedule.setupTask(it) }
                    true
                },
            ),
            destinations?.let { states ->
                Preference.PreferenceGroup(
                    title = stringResource(MR.strings.backup_save_to),
                    preferenceItems = states.map { state ->
                        val page = graph.backupDestinationPages.firstOrNull { it.destinationId == state.destination.id }
                        val openPlace = page?.rememberOpenPlace()
                        Preference.PreferenceItem.CustomPreference(title = stringResource(state.destination.name)) {
                            BackupDestinationRow(
                                state = state,
                                onAutomaticChange = { setAutomatic(state.destination.id, it) },
                                onOpen = { navigator.push(BackupDestinationScreen(state.destination.id)) },
                                onSetUp = { openPlace?.invoke() },
                            )
                        }
                    } + Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.backup_save_to_info)),
                )
            },
            Preference.PreferenceItem.TextPreference(
                title = stringResource(MR.strings.backup_whats_included),
                subtitle = automaticContentsSummary(contents, profiles),
                opensPage = true,
                onClick = { navigator.push(AutomaticContentsScreen()) },
            ),
        )
    }
}

/** The intervals automatic backups can run at, in hours, and their names; 0 is off. */
@Composable
fun backupIntervalEntries(): Map<Int, String> = mapOf(
    0 to stringResource(MR.strings.off),
    6 to stringResource(MR.strings.update_6hour),
    12 to stringResource(MR.strings.update_12hour),
    24 to stringResource(MR.strings.update_24hour),
    48 to stringResource(MR.strings.update_48hour),
    168 to stringResource(MR.strings.update_weekly),
)
