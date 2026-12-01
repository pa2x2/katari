package eu.kanade.presentation.more.settings.screen.data.destination

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.control.StepperKind
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.theme.ContentTone
import app.katari.ui.di.LocalAppUiGraph
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.PreferenceScaffold
import eu.kanade.presentation.more.settings.screen.data.contents.backupProfiles
import eu.kanade.presentation.more.settings.screen.data.contents.holdsAnything
import eu.kanade.presentation.util.LocalBackPress
import eu.kanade.presentation.util.Screen
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** One backup destination: how its backups went, Back up now, where it keeps them and how many. */
class BackupDestinationScreen(private val destinationId: String) : Screen() {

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

/** When the destination last took a backup, or that one is under way, and how it stands now, with Back up now. */
@Composable
private fun LastBackupRow(state: BackupDestinationState, canBackUp: Boolean, onBackUp: () -> Unit) {
    val summary = backupDestinationSummary(state)
    // A failure or a wait says more than how many are kept
    val showsSummary = summary.tone != ContentTone.Inherit
    SettingsRow(
        title = backupHeadline(state),
        subtitle = if (showsSummary) {
            summary.text
        } else {
            pluralStringResource(MR.plurals.backup_kept, state.kept, state.kept).takeIf { state.lastBackupAt > 0 }
        },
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
