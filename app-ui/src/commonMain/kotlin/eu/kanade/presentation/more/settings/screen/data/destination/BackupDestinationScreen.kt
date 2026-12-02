package eu.kanade.presentation.more.settings.screen.data.destination

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.SettingsBackupRestore
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.control.StepperKind
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.theme.ContentTone
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.PreferenceScaffold
import eu.kanade.presentation.more.settings.screen.data.contents.backupProfiles
import eu.kanade.presentation.more.settings.screen.data.contents.holdsAnything
import eu.kanade.presentation.more.settings.screen.data.destination.backups.BackupListsPage
import eu.kanade.presentation.more.settings.screen.data.destination.backups.DestinationBackupsRow
import eu.kanade.presentation.more.settings.screen.data.destination.backups.DestinationBackupsScreen
import eu.kanade.presentation.more.settings.screen.data.destination.backups.rememberStoredBackupsViewModel
import eu.kanade.presentation.util.LocalBackPress
import eu.kanade.presentation.util.Screen
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** One backup destination: how its backups went, Back up now, the backups it holds, where it keeps them and how many. */
class BackupDestinationScreen(private val destinationId: String) : Screen(), BackupListsPage {

    @Composable
    override fun Content() {
        val graph = LocalAppUiGraph.current
        val model = metroViewModel<BackupDestinationsViewModel>()
        val states by model.states.collectAsState()
        val state = states.firstOrNull { it.destination.id == destinationId } ?: return
        val page = remember(graph) { graph.backupDestinationPages.firstOrNull { it.destinationId == destinationId } }
        val contents by graph.backupPreferences.automaticContents.collectAsState()
        val profiles = remember(graph) { backupProfiles(graph.profileManager) }
        val messages = rememberScreenMessages()
        val scope = rememberCoroutineScope()
        val navigator = LocalNavigator.currentOrThrow
        val backups = rememberStoredBackupsViewModel()
        val loads by backups.loads.collectAsState()
        // Listed afresh once the destination is set up and after each backup it takes, which its count then includes
        LaunchedEffect(state.isSetUp, state.lastBackupAt) {
            if (state.isSetUp) backups.reload(destinationId)
        }

        PreferenceScaffold(
            titleRes = state.destination.name,
            onBackPressed = LocalBackPress.current,
            itemsProvider = {
                buildList<Preference> {
                    add(
                        Preference.PreferenceItem.CustomPreference(title = backupHeadline(state)) {
                            LastBackupRow(
                                state = state,
                                canBackUp = state.isSetUp && contents.holdsAnything(profiles),
                                onBackUp = {
                                    scope.launch {
                                        if (model.isManualBackupRunning()) {
                                            messages.show(MR.strings.backup_in_progress)
                                        } else {
                                            model.backUpNow(destinationId)
                                        }
                                    }
                                },
                            )
                        },
                    )
                    if (state.isSetUp) {
                        add(
                            Preference.PreferenceItem.CustomPreference(
                                title = stringResource(MR.strings.backup_backups),
                            ) {
                                DestinationBackupsRow(
                                    title = stringResource(MR.strings.backup_backups),
                                    icon = MaterialSymbols.Rounded.SettingsBackupRestore,
                                    place = state.place,
                                    load = loads[destinationId],
                                    onOpen = { navigator.push(DestinationBackupsScreen(destinationId)) },
                                    onRetry = { backups.reload(destinationId) },
                                )
                            },
                        )
                    }
                    page?.let { addAll(it.placeItems(state.place)) }
                    add(
                        Preference.PreferenceGroup(
                            title = stringResource(MR.strings.backup_keep_header),
                            preferenceItems = listOfNotNull(
                                Preference.PreferenceItem.StepperPreference(
                                    preference = graph.backupPreferences.keep(destinationId),
                                    valueRange = KEEP_RANGE,
                                    step = 1,
                                    kind = StepperKind.Amount,
                                    decreaseContentDescription = stringResource(MR.strings.backup_keep_fewer),
                                    increaseContentDescription = stringResource(MR.strings.backup_keep_more),
                                    editContentDescription = stringResource(MR.strings.backup_keep_edit),
                                    title = stringResource(MR.strings.backup_keep),
                                    subtitle = stringResource(MR.strings.backup_keep_summary),
                                ),
                                page?.note?.let { Preference.PreferenceItem.InfoPreference(stringResource(it)) },
                            ),
                        ),
                    )
                }
            },
        )
    }

    private companion object {
        val KEEP_RANGE = 1..30
    }
}

/**
 * When the destination last took a backup, or that one is under way, and a failure or wait it stands in, with Back up
 * now. How many it keeps is the Backups row's to say.
 */
@Composable
private fun LastBackupRow(state: BackupDestinationState, canBackUp: Boolean, onBackUp: () -> Unit) {
    val summary = backupDestinationSummary(state)
    SettingsRow(
        title = backupHeadline(state),
        subtitle = summary.text.takeIf { summary.tone != ContentTone.Inherit },
        subtitleTone = summary.tone,
        icon = state.destination.icon,
        iconAlert = summary.isProblem,
        trailing = {
            Button(
                label = stringResource(MR.strings.action_back_up_now),
                onClick = onBackUp,
                style = ButtonStyle.Tonal,
                size = ButtonSize.Small,
                enabled = canBackUp && !state.isBackingUp,
                loading = state.isBackingUp,
            )
        },
    )
}
