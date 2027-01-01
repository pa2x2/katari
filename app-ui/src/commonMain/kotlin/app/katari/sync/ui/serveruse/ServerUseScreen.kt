package app.katari.sync.ui.serveruse

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.navigation.ScreenAction
import app.katari.sync.client.backup.SyncServerDestination
import app.katari.sync.client.status.SyncStatus
import app.katari.sync.ui.firstsync.FirstSyncScreen
import app.katari.sync.ui.signin.SyncJoinOrigin
import app.katari.sync.ui.status.rememberSyncStatus
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationsViewModel
import eu.kanade.presentation.util.Screen
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Asks, once a device joined an account it didn't sync with, whether it syncs there, keeps its backups there or both
 * (D017). Syncing starts with the first sync. Leaving without an answer leaves the device signed in without syncing,
 * which the Sync page can change.
 */
class ServerUseScreen : Screen() {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val model = metroViewModel<ServerUseViewModel>()
        val destinations = metroViewModel<BackupDestinationsViewModel>()
        val changing by model.changing.collectAsState()
        val changed by model.changed.collectAsState()
        val link = rememberSyncStatus()?.link as? SyncStatus.Link.NotSyncing
        val messages = rememberScreenMessages()
        val failed = stringResource(MR.strings.sync_use_change_failed)
        // Signing in syncs, as it did before a device could keep only backups
        var chosen by rememberSaveable { mutableStateOf(ServerUseOption.SYNC_AND_BACKUPS) }

        LaunchedEffect(changed) {
            when (val shown = changed) {
                null -> return@LaunchedEffect
                is ServerUseChange.Syncing -> {
                    navigator.popUntil { it is SyncJoinOrigin }
                    if (shown.choicesWaiting) navigator.push(FirstSyncScreen())
                }
                ServerUseChange.BackupsOnly -> navigator.popUntil { it is SyncJoinOrigin }
                ServerUseChange.Failed -> messages.show(failed, long = true)
            }
            model.acted()
        }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.sync_use_title),
                    navigateUp = navigator::pop,
                )
            },
            actions = listOf(
                ScreenAction(
                    label = stringResource(MR.strings.action_continue),
                    onClick = {
                        destinations.setAutomatic(SyncServerDestination.ID, automatic = chosen.backsUp)
                        model.setSyncing(chosen.syncs)
                    },
                    loading = changing,
                ),
            ),
        ) { contentPadding ->
            RowList(contentPadding = contentPadding) {
                link?.let {
                    item {
                        RowGroupNote(
                            stringResource(MR.strings.sync_use_signed_in, it.accountName.orEmpty(), it.server.host),
                        )
                    }
                }
                rowGroupItems(ServerUseOption.entries, key = { it.name }) { option ->
                    ChoiceRow(
                        title = stringResource(option.title),
                        subtitle = stringResource(option.summary),
                        selected = chosen == option,
                        onClick = { chosen = option },
                        enabled = !changing,
                    )
                }
            }
        }
    }
}

private enum class ServerUseOption(
    val syncs: Boolean,
    val backsUp: Boolean,
    val title: StringResource,
    val summary: StringResource,
) {
    SYNC_AND_BACKUPS(
        syncs = true,
        backsUp = true,
        title = MR.strings.sync_use_sync,
        summary = MR.strings.sync_use_sync_summary,
    ),
    SYNC(
        syncs = true,
        backsUp = false,
        title = MR.strings.sync_use_sync_only,
        summary = MR.strings.sync_use_sync_only_summary,
    ),
    BACKUPS(
        syncs = false,
        backsUp = true,
        title = MR.strings.sync_use_backups,
        summary = MR.strings.sync_use_backups_summary,
    ),
}
