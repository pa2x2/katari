package eu.kanade.presentation.more.settings.screen.data.destination.backups

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.EmptyScreenAction
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.NoResults
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.feedback.ProblemContent
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.files.DocumentAccess
import app.katari.presentation.kit.files.DocumentPickerRequest
import app.katari.presentation.kit.files.rememberDocumentPicker
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.screen.data.BackupSection
import eu.kanade.presentation.more.settings.screen.data.RestoreBackupScreen
import eu.kanade.presentation.more.settings.screen.data.RestorePath
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.backup.destination.StoredBackup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The backups one destination holds, by the device that made them where it keeps several devices' (D014): this
 * device's first, then the others', the removed ones' and the uploaded ones. A backup restores when picked; its menu
 * saves a copy as a file or deletes it. Opened from Restore backup or the destination's page, whose count follows what
 * is deleted here ([BackupListsPage]).
 */
class DestinationBackupsScreen(private val destinationId: String) : Screen(), RestorePath {

    @Composable
    override fun Content() {
        val graph = LocalAppUiGraph.current
        val navigator = LocalNavigator.currentOrThrow
        val messages = rememberScreenMessages()
        val scope = rememberCoroutineScope()
        val destination = remember(graph) { graph.backupDestinations[destinationId] } ?: return
        val page = remember(graph) { graph.backupDestinationPages.firstOrNull { it.destinationId == destinationId } }
        val model = rememberStoredBackupsViewModel()
        val loads by model.loads.collectAsState()
        val fetching by model.fetching.collectAsState()
        LaunchedEffect(model) { model.load(destinationId) }

        var copying by remember { mutableStateOf<StoredBackup?>(null) }
        var deleting by remember { mutableStateOf<StoredBackup?>(null) }
        val failed = stringResource(MR.strings.restore_fetch_failed)

        // Runs [action], telling the person when the destination couldn't give the backup or do what was asked
        fun act(action: suspend () -> Unit) {
            scope.launch {
                try {
                    action()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logcat(LogPriority.WARN, e) { "A backup of $destinationId couldn't be used" }
                    messages.show(listOfNotNull(failed, e.message).joinToString(": "), long = true)
                }
            }
        }

        val saveCopy = rememberDocumentPicker(
            DocumentPickerRequest.CreateDocument("application/*", keepAccess = DocumentAccess.ReadWrite),
        ) { pick ->
            val backup = copying ?: return@rememberDocumentPicker
            copying = null
            if (pick != null) {
                act {
                    model.saveCopy(destinationId, backup, pick.uri)
                    messages.show(MR.strings.restore_copy_saved)
                }
            }
        }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(destination.name),
                    navigateUp = navigator::pop,
                )
            },
        ) { contentPadding ->
            when (val load = loads[destinationId]) {
                is BackupListLoad.Failed -> ProblemContent(
                    message = stringResource(MR.strings.restore_list_failed, load.message),
                    actions = listOf(
                        ProblemAction(
                            label = stringResource(MR.strings.action_retry),
                            onClick = { model.reload(destinationId) },
                            icon = MaterialSymbols.Rounded.Refresh,
                        ),
                    ),
                    modifier = Modifier.padding(contentPadding),
                )
                is BackupListLoad.Loaded -> RowList(contentPadding = contentPadding) {
                    if (load.backups.isEmpty()) {
                        item {
                            NoResults(
                                message = stringResource(MR.strings.restore_no_backups),
                                reason = EmptyReason.Nothing,
                            )
                        }
                    }
                    storedBackupSets(load.backups).forEach { set ->
                        item(key = set.key) {
                            BackupSection(
                                title = set.title(),
                                rows = set.backups.map { backup ->
                                    @Composable {
                                        StoredBackupRow(
                                            backup = backup,
                                            isFetching = fetching == backup.id,
                                            onRestore = {
                                                act {
                                                    navigator.push(
                                                        RestoreBackupScreen(model.fetch(destinationId, backup)),
                                                    )
                                                }
                                            },
                                            onSaveCopy = {
                                                copying = backup
                                                if (!saveCopy.launch(graph.backupFileNames.newFileName())) {
                                                    copying = null
                                                    messages.show(MR.strings.file_picker_error)
                                                }
                                            }.takeIf { saveCopy.isAvailable },
                                            onDelete = { deleting = backup },
                                        )
                                    }
                                },
                            )
                        }
                    }
                    page?.backupsNote?.let { note ->
                        item { RowGroupNote(stringResource(note), showIcon = true) }
                    }
                }
                else -> LoadingScreen()
            }
        }

        deleting?.let { backup ->
            ConfirmDialog(
                title = stringResource(MR.strings.restore_delete_title),
                text = stringResource(MR.strings.restore_delete_text, stringResource(destination.name)),
                confirmLabel = stringResource(MR.strings.action_delete),
                onConfirm = {
                    deleting = null
                    act { model.delete(destinationId, backup) }
                },
                onDismissRequest = { deleting = null },
                destructive = true,
            )
        }
    }
}
