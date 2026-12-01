package eu.kanade.presentation.more.settings.screen.data.restoresource

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Description
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.surface.NoticeCard
import app.katari.presentation.kit.surface.NoticeTone
import app.katari.presentation.kit.theme.ContentTone
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.screen.data.BackupSection
import eu.kanade.presentation.more.settings.screen.data.RestoreBackupScreen
import eu.kanade.presentation.more.settings.screen.data.RestorePath
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationState
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationsViewModel
import eu.kanade.presentation.more.settings.screen.data.rememberBackupFilePicker
import eu.kanade.presentation.more.settings.screen.data.rememberBackupTimeText
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinationPlace
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Restore backup: a file the person chooses, or a backup one of the destinations holds (D019). Each destination lists
 * its backups on its own, so a slow or unreachable one never holds up the others; one opens its backups on a page of
 * their own.
 */
class RestoreSourcesScreen : Screen(), RestorePath {

    @Composable
    override fun Content() {
        val graph = LocalAppUiGraph.current
        val navigator = LocalNavigator.currentOrThrow
        val messages = rememberScreenMessages()
        val backupSystemWarning = remember(graph) { graph.backupSystemWarning }
        val destinations by metroViewModel<BackupDestinationsViewModel>().states.collectAsState()
        val model = metroViewModel<RestoreSourcesViewModel>()
        val loads by model.loads.collectAsState()
        LaunchedEffect(model) { graph.backupDestinations.all.forEach { model.load(it.id) } }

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
                    scrollBehavior = it,
                )
            },
        ) { contentPadding ->
            RowList(contentPadding = contentPadding) {
                if (backupSystemWarning.applies) {
                    item { NoticeCard(stringResource(MR.strings.restore_miui_warning), NoticeTone.Warning) }
                }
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
                item {
                    BackupSection(
                        title = stringResource(MR.strings.restore_destinations),
                        rows = destinations.map { state ->
                            @Composable {
                                RestoreDestinationRow(
                                    state = state,
                                    load = loads[state.destination.id],
                                    onOpen = { navigator.push(DestinationBackupsScreen(state.destination.id)) },
                                    onRetry = { model.reload(state.destination.id) },
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

/** A destination and how listing its backups went: still listing, failed with Retry, or how many it holds. */
@Composable
private fun RestoreDestinationRow(
    state: BackupDestinationState,
    load: BackupListLoad?,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
) {
    val title = stringResource(state.destination.name)
    val place = state.place
    when {
        place is BackupDestinationPlace.NeedsSetup -> SettingsRow(
            title = title,
            subtitle = stringResource(place.reason),
            icon = state.destination.icon,
            enabled = false,
        )
        load is BackupListLoad.Failed -> SettingsRow(
            title = title,
            subtitle = stringResource(MR.strings.restore_list_failed, load.message),
            subtitleTone = ContentTone.Error,
            icon = state.destination.icon,
            iconAlert = true,
            trailing = {
                Button(
                    label = stringResource(MR.strings.action_retry),
                    onClick = onRetry,
                    style = ButtonStyle.Tonal,
                    size = ButtonSize.Small,
                )
            },
        )
        load is BackupListLoad.Loaded -> SettingsRow(
            title = title,
            subtitle = loadedSummary(load),
            icon = state.destination.icon,
            onClick = onOpen,
        )
        else -> SettingsRow(
            title = title,
            subtitle = stringResource(MR.strings.loading),
            icon = state.destination.icon,
            onClick = onOpen,
        )
    }
}

/** Such as "7 backups · 3 devices · newest Nov 30, 2026, 9:41 AM". */
@Composable
private fun loadedSummary(load: BackupListLoad.Loaded): String {
    val backups = load.backups
    if (backups.isEmpty()) return stringResource(MR.strings.restore_no_backups)
    val devices = backups.mapNotNull { it.device?.name }.distinct().size
    return listOfNotNull(
        pluralStringResource(MR.plurals.backup_count, backups.size, backups.size),
        pluralStringResource(MR.plurals.backup_device_count, devices, devices).takeIf { devices > 1 },
        stringResource(MR.strings.restore_newest, rememberBackupTimeText(backups.maxOf { it.madeAt })),
    ).joinToString(" · ")
}
