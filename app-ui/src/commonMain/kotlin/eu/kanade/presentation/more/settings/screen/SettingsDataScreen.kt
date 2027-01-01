package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import app.katari.backupconversion.BringOverScreen
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.media.EntryMediaCacheClearResult
import app.katari.entry.interactions.media.EntryMediaCacheId
import app.katari.entry.interactions.media.EntryMediaCacheSetting
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.Help
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.files.DocumentPickerRequest
import app.katari.presentation.kit.files.rememberDocumentPicker
import app.katari.presentation.kit.list.ControlRow
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.data.CreateBackupScreen
import eu.kanade.presentation.more.settings.screen.data.DownloadsSizeRow
import eu.kanade.presentation.more.settings.screen.data.LibraryExportColumnsDialog
import eu.kanade.presentation.more.settings.screen.data.StorageSpaceRow
import eu.kanade.presentation.more.settings.screen.data.StorageVolume
import eu.kanade.presentation.more.settings.screen.data.automatic.AutomaticBackupsScreen
import eu.kanade.presentation.more.settings.screen.data.automatic.automaticBackupsState
import eu.kanade.presentation.more.settings.screen.data.automatic.automaticBackupsSummary
import eu.kanade.presentation.more.settings.screen.data.caches.ClearCachesOnLaunchRow
import eu.kanade.presentation.more.settings.screen.data.canChooseBackupFile
import eu.kanade.presentation.more.settings.screen.data.collectPickedStorageDirectory
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationsViewModel
import eu.kanade.presentation.more.settings.screen.data.rememberRestoreBackupLauncher
import eu.kanade.presentation.more.settings.screen.data.rememberStorageLocationPicker
import eu.kanade.presentation.more.settings.screen.data.rememberStorageLocationProblem
import eu.kanade.presentation.more.settings.screen.data.rememberStorageLocationState
import eu.kanade.presentation.more.settings.screen.data.storageLocationDisplayPath
import eu.kanade.presentation.more.settings.widget.preferenceHighlight
import eu.kanade.tachiyomi.data.export.LibraryExporter
import eu.kanade.tachiyomi.data.export.LibraryExporter.ExportOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.Constants
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.storage.service.StorageLocationState
import tachiyomi.domain.storage.service.StoragePreferences
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.text.joinToNames
import tachiyomi.presentation.core.i18n.fileSize
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

class SettingsDataScreen : SearchableSettings() {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.label_data_storage

    @Composable
    override fun RowScope.AppBarAction() {
        val uriHandler = LocalUriHandler.current
        IconButton(
            icon = MaterialSymbols.AutoMirroredRounded.Help,
            contentDescription = stringResource(MR.strings.onboarding_storage_help_action),
            onClick = { uriHandler.openUri(HELP_URL) },
        )
    }

    @Composable
    override fun getPreferences(): List<Preference> {
        val graph = LocalAppUiGraph.current
        val backupPreferences = graph.backupPreferences
        val storagePreferences = graph.storagePreferences

        return listOf(
            getStorageGroup(storagePreferences = storagePreferences),
            getBackupAndRestoreGroup(backupPreferences = backupPreferences),
            getCachesGroup(),
            getExportGroup(),
        )
    }

    @Composable
    private fun getStorageGroup(storagePreferences: StoragePreferences): Preference.PreferenceGroup {
        val volumes = LocalAppUiGraph.current.storageVolumes
        val storages by produceState(emptyList<StorageVolume>(), volumes) {
            value = withContext(Dispatchers.IO) { volumes.volumes() }
        }
        val locationState = rememberStorageLocationState()
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_storage),
            preferenceItems = buildList {
                add(getStorageLocationPref(storagePreferences = storagePreferences))
                // Without the folder there is nothing to count
                if (locationState != StorageLocationState.Gone && locationState != StorageLocationState.NotPicked) {
                    add(
                        Preference.PreferenceItem.CustomPreference(title = stringResource(MR.strings.downloads)) {
                            DownloadsSizeRow(Modifier.preferenceHighlight())
                        },
                    )
                }
                storages.forEach { volume ->
                    add(
                        Preference.PreferenceItem.CustomPreference(title = volume.name) {
                            StorageSpaceRow(volumes, volume)
                        },
                    )
                }
                add(Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.pref_storage_location_info)))
            },
        )
    }

    @Composable
    private fun getStorageLocationPref(
        storagePreferences: StoragePreferences,
    ): Preference.PreferenceItem.CustomPreference {
        val title = stringResource(MR.strings.pref_storage_location)
        // Outside the row, which leaves the list while it is scrolled away
        val pickStorageLocation = rememberStorageLocationPicker()
        val canPick = LocalAppUiGraph.current.storageManager.canPickLocation
        return Preference.PreferenceItem.CustomPreference(title = title) {
            val pickedLocation = collectPickedStorageDirectory(storagePreferences)
            val problem = rememberStorageLocationProblem()
            SettingsRow(
                title = title,
                modifier = Modifier.preferenceHighlight(),
                subtitle = if (pickedLocation == null) {
                    stringResource(MR.strings.no_location_set)
                } else {
                    storageLocationDisplayPath(pickedLocation)
                },
                below = problem?.let { { Text(it, role = TextRole.Supporting, tone = ContentTone.Error) } },
                onClick = pickStorageLocation.takeIf { canPick },
            )
        }
    }

    @Composable
    private fun getBackupAndRestoreGroup(backupPreferences: BackupPreferences): Preference.PreferenceGroup {
        val graph = LocalAppUiGraph.current
        val backupCreateSchedule = remember(graph) { graph.backupCreateSchedule }
        val navigator = LocalNavigator.currentOrThrow

        val restoreBackup = rememberRestoreBackupLauncher()
        val convertedFormats = remember(graph) { graph.backupConverter.formats }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.label_backup),
            preferenceItems = listOfNotNull(
                // Manual actions
                Preference.PreferenceItem.CustomPreference(
                    title = stringResource(MR.strings.label_backup),
                ) {
                    ControlRow {
                        Row(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                            Button(
                                label = stringResource(MR.strings.pref_create_backup),
                                onClick = { navigator.push(CreateBackupScreen()) },
                                modifier = Modifier.weight(1f),
                                style = ButtonStyle.Tonal,
                            )
                            Button(
                                label = stringResource(MR.strings.pref_restore_backup),
                                onClick = { restoreBackup() },
                                modifier = Modifier.weight(1f),
                                style = ButtonStyle.Tonal,
                            )
                        }
                    }
                },

                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.backup_conversion_title),
                    subtitle = pluralStringResource(
                        MR.plurals.backup_conversion_entry_summary,
                        convertedFormats.size,
                        convertedFormats.map { it.appName }.joinToNames(),
                    ),
                    opensPage = true,
                    onClick = { navigator.push(BringOverScreen()) },
                ).takeIf { canChooseBackupFile() },

                automaticBackupsRow(backupPreferences).takeIf { backupCreateSchedule.isAutomaticBackupOffered },
            ),
        )
    }

    @Composable
    private fun automaticBackupsRow(backupPreferences: BackupPreferences): Preference.PreferenceItem.CustomPreference {
        val navigator = LocalNavigator.currentOrThrow
        val title = stringResource(MR.strings.pref_automatic_backups)
        return Preference.PreferenceItem.CustomPreference(title = title) {
            val interval by backupPreferences.backupInterval.collectAsState()
            val states by metroViewModel<BackupDestinationsViewModel>().states.collectAsState()
            val state = automaticBackupsState(interval, states)
            SettingsRow(
                title = title,
                modifier = Modifier.preferenceHighlight(),
                subtitle = automaticBackupsSummary(interval, states),
                below = state?.let { { Text(it.text, role = TextRole.Supporting, tone = it.tone) } },
                opensPage = true,
                onClick = { navigator.push(AutomaticBackupsScreen()) },
            )
        }
    }

    @Composable
    private fun getCachesGroup(): Preference.PreferenceGroup {
        val context = currentPlatformContext()
        val messages = rememberScreenMessages()
        val scope = rememberCoroutineScope()
        val graph = LocalAppUiGraph.current
        val mediaCacheFeature = remember(graph) { graph.entryMediaCacheFeature }
        val mediaCacheSettings = remember(mediaCacheFeature) { mediaCacheFeature.settings() }
        var cacheSizeSema by remember { mutableIntStateOf(0) }
        val cacheSizes by produceState(emptyMap<EntryMediaCacheId, Long>(), mediaCacheSettings, cacheSizeSema) {
            value = withContext(Dispatchers.IO) {
                mediaCacheSettings.mapNotNull { setting ->
                    mediaCacheFeature.sizeBytes(setting.id)?.let { setting.id to it }
                }.toMap()
            }
        }

        fun clear(setting: EntryMediaCacheSetting) {
            scope.launchNonCancellable {
                when (val result = mediaCacheFeature.clear(setting.id)) {
                    is EntryMediaCacheClearResult.Cleared -> {
                        withUIContext {
                            messages.show(context.stringResource(MR.strings.cache_deleted, result.deletedFiles))
                            cacheSizeSema++
                        }
                    }
                    is EntryMediaCacheClearResult.Failed -> {
                        logcat(LogPriority.ERROR, result.error)
                        withUIContext { messages.show(MR.strings.cache_delete_error) }
                    }
                    is EntryMediaCacheClearResult.Inapplicable -> {
                        withUIContext { messages.show(MR.strings.cache_delete_error) }
                    }
                }
            }
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_caches),
            visible = mediaCacheSettings.isNotEmpty(),
            preferenceItems = mediaCacheSettings.map { setting ->
                val size = cacheSizes[setting.id]
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(setting.name),
                    subtitle = size?.let { fileSize(it) },
                    widget = {
                        Button(
                            label = stringResource(MR.strings.action_clear),
                            onClick = { clear(setting) },
                            style = ButtonStyle.Tonal,
                            size = ButtonSize.Small,
                            enabled = size != null && size > 0,
                        )
                    },
                )
            } + Preference.PreferenceItem.CustomPreference(title = stringResource(MR.strings.clear_caches_on_launch)) {
                ClearCachesOnLaunchRow(mediaCacheSettings)
            },
        )
    }

    @Composable
    private fun getExportGroup(): Preference.PreferenceGroup {
        var showDialog by remember { mutableStateOf(false) }
        var exportOptions by remember {
            mutableStateOf(
                ExportOptions(
                    includeTitle = true,
                    includeAuthor = true,
                    includeArtist = true,
                ),
            )
        }

        val graph = LocalAppUiGraph.current
        val messages = rememberScreenMessages()
        val scope = rememberCoroutineScope()
        val entryRepository = remember(graph) { graph.entryRepository }
        var favorites by remember { mutableStateOf<List<Entry>>(emptyList()) }
        LaunchedEffect(Unit) {
            favorites = entryRepository.getFavorites()
        }

        val saveFileLauncher = rememberDocumentPicker(DocumentPickerRequest.CreateDocument("text/csv")) { pick ->
            pick?.let {
                scope.launch {
                    LibraryExporter.exportToCsv(
                        documents = graph.libraryExportDocuments,
                        uri = it.uri,
                        favorites = favorites,
                        options = exportOptions,
                        onExportComplete = {
                            scope.launch(Dispatchers.Main) {
                                messages.show(MR.strings.library_exported)
                            }
                        },
                    )
                }
            }
        }

        if (showDialog) {
            LibraryExportColumnsDialog(
                options = exportOptions,
                onConfirm = { options ->
                    exportOptions = options
                    if (!saveFileLauncher.launch("katari_library.csv")) messages.show(MR.strings.file_picker_error)
                },
                onDismissRequest = { showDialog = false },
            )
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.export),
            visible = saveFileLauncher.isAvailable,
            preferenceItems = listOf(
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.library_list),
                    subtitle = stringResource(MR.strings.library_list_summary),
                    onClick = { showDialog = true },
                ),
            ),
        )
    }

    companion object {
        const val HELP_URL = "${Constants.URL_DOCS}backups-and-storage/"
    }
}
