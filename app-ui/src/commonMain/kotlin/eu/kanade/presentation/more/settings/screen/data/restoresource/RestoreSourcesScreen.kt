package eu.kanade.presentation.more.settings.screen.data.restoresource

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Description
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.surface.NoticeCard
import app.katari.presentation.kit.surface.NoticeTone
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.screen.data.BackupSection
import eu.kanade.presentation.more.settings.screen.data.RestoreBackupScreen
import eu.kanade.presentation.more.settings.screen.data.RestorePath
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationPage
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationsViewModel
import eu.kanade.presentation.more.settings.screen.data.destination.backups.BackupListLoad
import eu.kanade.presentation.more.settings.screen.data.destination.backups.BackupListsPage
import eu.kanade.presentation.more.settings.screen.data.destination.backups.DestinationBackupsRow
import eu.kanade.presentation.more.settings.screen.data.destination.backups.DestinationBackupsScreen
import eu.kanade.presentation.more.settings.screen.data.destination.backups.rememberStoredBackupsViewModel
import eu.kanade.presentation.more.settings.screen.data.rememberBackupFilePicker
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinationPlace
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Restore backup: a file the person chooses, or a backup one of the destinations holds (D019). Each destination lists
 * its backups on its own, so a slow or unreachable one never holds up the others; one opens its backups on a page of
 * their own. A destination that isn't set up on this device is set up from its row. Backups Katari made before a big
 * change are listed after them, once there are any.
 */
class RestoreSourcesScreen : Screen(), RestorePath, BackupListsPage {

    @Composable
    override fun Content() {
        val graph = LocalAppUiGraph.current
        val navigator = LocalNavigator.currentOrThrow
        val messages = rememberScreenMessages()
        val backupSystemWarning = remember(graph) { graph.backupSystemWarning }
        val destinations by metroViewModel<BackupDestinationsViewModel>().states.collectAsState()
        val model = rememberStoredBackupsViewModel()
        val loads by model.loads.collectAsState()
        // One set up from here is listed as soon as it is
        LaunchedEffect(destinations) {
            destinations.forEach { state ->
                when (state.place) {
                    is BackupDestinationPlace.Ready -> model.load(state.destination.id)
                    is BackupDestinationPlace.NeedsSetup -> model.forget(state.destination.id)
                    null -> Unit
                }
            }
        }
        val beforeChanges = remember(graph) { graph.backupDestinations.beforeChanges }
        LaunchedEffect(beforeChanges) { model.load(beforeChanges.id) }
        val setUps = graph.backupDestinationPages.associateBy(BackupDestinationPage::destinationId)
            .mapValues { (_, page) -> page.setUpToRestoreHint to page.rememberOpenPlace() }

        val chooseFile = rememberBackupFilePicker(mimeType = "*/*") { uri ->
            if (uri == null) {
                messages.show(MR.strings.file_null_uri_error)
            } else {
                navigator.push(RestoreBackupScreen(uri))
            }
        }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.pref_restore_backup),
                    navigateUp = navigator::pop,
                )
            },
        ) { contentPadding ->
            RowList(contentPadding = contentPadding) {
                if (backupSystemWarning.applies) {
                    item { NoticeCard(stringResource(MR.strings.restore_miui_warning), NoticeTone.Warning) }
                }
                if (chooseFile != null) {
                    item {
                        BackupSection(
                            rows = listOf {
                                SettingsRow(
                                    title = stringResource(MR.strings.restore_choose_file),
                                    subtitle = stringResource(MR.strings.restore_choose_file_summary),
                                    icon = MaterialSymbols.Rounded.Description,
                                    onClick = chooseFile,
                                )
                            },
                        )
                    }
                }
                item {
                    BackupSection(
                        title = stringResource(MR.strings.restore_destinations),
                        rows = destinations.map { state ->
                            @Composable {
                                val (setUpHint, setUp) = setUps[state.destination.id] ?: (null to {})
                                DestinationBackupsRow(
                                    title = stringResource(state.destination.name),
                                    icon = state.destination.icon,
                                    place = state.place,
                                    load = loads[state.destination.id],
                                    onOpen = { navigator.push(DestinationBackupsScreen(state.destination.id)) },
                                    onRetry = { model.reload(state.destination.id) },
                                    onSetUp = setUp,
                                    setUpHint = setUpHint,
                                )
                            }
                        },
                    )
                }
                val made = loads[beforeChanges.id]
                if (made is BackupListLoad.Loaded && made.backups.isNotEmpty()) {
                    item {
                        BackupSection(
                            rows = listOf {
                                DestinationBackupsRow(
                                    title = stringResource(beforeChanges.name),
                                    icon = beforeChanges.icon,
                                    place = null,
                                    load = made,
                                    onOpen = { navigator.push(DestinationBackupsScreen(beforeChanges.id)) },
                                    onRetry = { model.reload(beforeChanges.id) },
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}
