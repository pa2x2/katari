package eu.kanade.tachiyomi.data.backup.restore

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.download.EntryDownloadMaintenanceFeature
import app.katari.entry.interactions.persistence.backup.EntryBackupRestoreSession
import app.katari.entry.interactions.persistence.backup.EntryBackupRestoreSessionId
import app.katari.profiles.core.Profile
import app.katari.profiles.core.ProfileConstants
import app.katari.profiles.core.ProfileDatabase
import app.katari.profiles.core.ProfileIdentity
import app.katari.profiles.core.ProfileScopedBackup
import app.katari.profiles.core.ProfileStore
import app.katari.profiles.core.matchProfiles
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.data.backup.BackupDecoder
import eu.kanade.tachiyomi.data.backup.destination.BackupBeforeChange
import eu.kanade.tachiyomi.data.backup.extensions.BackedUpFileExtensions
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupCategoryUpdateRules
import eu.kanade.tachiyomi.data.backup.models.BackupEntry
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionStore
import eu.kanade.tachiyomi.data.backup.models.BackupFileExtension
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupSourcePreferences
import eu.kanade.tachiyomi.data.backup.restore.entries.EntryRestoreCoordinator
import eu.kanade.tachiyomi.data.backup.restore.restorers.CategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.EntryRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.ExtensionStoreRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.PreferenceRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.SourceNamesRestorer
import eu.kanade.tachiyomi.data.backup.sourcekeys.RestoredSourceKeys
import eu.kanade.tachiyomi.data.backup.storage.BackupWorkingFiles
import eu.kanade.tachiyomi.data.backup.stream.BackupSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.Database
import tachiyomi.domain.backup.model.RestoreOptions
import tachiyomi.domain.backup.service.BackupCreateSchedule
import tachiyomi.domain.library.service.LibraryUpdateSchedule
import tachiyomi.domain.source.identity.SourceIdentityRepository
import tachiyomi.domain.storage.DocumentUri
import tachiyomi.domain.work.WorkOutcome
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch

@OptIn(ExperimentalAtomicApi::class)
@AssistedInject
class BackupRestorer(
    @Assisted private val reporter: BackupRestoreReporter,
    @Assisted private val isSync: Boolean,
    private val status: BackupRestoreStatus,
    private val context: PlatformContext,
    private val workingFiles: BackupWorkingFiles,
    private val database: Database,
    private val backupDecoder: BackupDecoder,
    private val categoriesRestorer: CategoriesRestorer,
    private val preferenceRestorer: PreferenceRestorer,
    private val extensionStoreRestorer: ExtensionStoreRestorer,
    private val entryRestorer: EntryRestorer,
    private val sourceNamesRestorer: SourceNamesRestorer,
    private val sourceIdentities: SourceIdentityRepository,
    private val profileDatabase: ProfileDatabase,
    private val profileStore: ProfileStore,
    private val downloadMaintenance: EntryDownloadMaintenanceFeature,
    private val fileExtensions: BackedUpFileExtensions,
    private val libraryUpdateSchedule: LibraryUpdateSchedule,
    private val backupCreateSchedule: BackupCreateSchedule,
    private val syncedRestore: SyncedRestore,
    private val backupBeforeChange: BackupBeforeChange,
) {
    @AssistedFactory
    fun interface Factory {
        fun create(reporter: BackupRestoreReporter, isSync: Boolean): BackupRestorer
    }

    private var restoreAmount = 0
    private val restoreProgress = AtomicInt(0)
    private val errors = CopyOnWriteArrayList<Pair<Date, String>>()

    /**
     * Mapping of source ID to source name from backup data
     */
    private var sourceMapping: Map<Long, String> = emptyMap()

    /** The profile on this device each of the backup's is, by uuid ([matchProfiles]); one that isn't here is made. */
    private var profilesHere: Map<String, String> = emptyMap()

    private val restoredProfiles = CopyOnWriteArrayList<Profile>()

    private var leftOutTitles = 0

    /** Restores the backup in [uri], telling the reporter how it ended, whether it completed, failed or was stopped. */
    suspend fun restore(uri: DocumentUri, options: RestoreOptions): WorkOutcome = try {
        restoreReporting(uri, options)
        WorkOutcome.Done
    } catch (e: CancellationException) {
        logcat(LogPriority.INFO) { "Restoring the backup was canceled" }
        reporter.onRestoreCanceled()
        throw e
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e) { "Restoring the backup failed" }
        reporter.onRestoreFailed(e.message)
        WorkOutcome.Failed
    }

    private suspend fun restoreReporting(uri: DocumentUri, options: RestoreOptions) {
        val startTime = System.currentTimeMillis()

        if (!isSync) status.started()
        try {
            restoreFromFile(uri, options)
        } catch (e: Throwable) {
            if (!isSync) status.stopped()
            throw e
        }

        // Invalidate download cache to ensure UI reflects any restored downloads
        if (options.libraryEntries) {
            try {
                val _ = downloadMaintenance.invalidateCaches()
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to invalidate download cache after restore" }
            }
        }

        val time = System.currentTimeMillis() - startTime

        val logFile = writeErrorLog()

        // One removed after the backup is gone again by now where the device syncs
        val (present, leftOut) = restoredProfiles.partition { profileDatabase.getProfileById(it.id)?.uuid == it.uuid }

        if (!isSync) status.restored(errors.size)
        reporter.onRestoreComplete(
            time,
            errors.size,
            logFile.parent,
            logFile.name,
            isSync,
            restoredProfileNames = present.map(Profile::name),
            leftOutProfileNames = leftOut.map(Profile::name),
            leftOutTitles = leftOutTitles,
        )
    }

    // The reporter and the status setup shows (D120) hear of the same progress; a library sync's restore isn't one the
    // user started, so only the reporter hears of it.
    private fun nameIn(profile: Profile, part: StringResource): String =
        context.stringResource(MR.strings.name_value, profile.name, context.stringResource(part))

    private fun reportProgress(content: String, progress: Int) {
        if (!isSync) status.progressed(progress, restoreAmount)
        reporter.onRestoreProgress(content, progress, restoreAmount, isSync)
    }

    private suspend fun restoreFromFile(uri: DocumentUri, options: RestoreOptions) {
        // Read once: a backup without profiles restores into the profile made for it, or the one that was active when
        // it started, even if another one is switched to meanwhile.
        val targetProfileId = options.newProfileId ?: profileStore.currentProfileId
        val summary = backupDecoder.summarize(uri)
        profilesHere = matchProfiles(
            summary.metadata.backupProfiles.map { ProfileIdentity(it.profile.uuid, it.profile.name) },
            profileDatabase.getProfiles().map { ProfileIdentity(it.uuid, it.name) },
        )
        if (!isSync) {
            reportProgress(context.stringResource(MR.strings.creating_backup), progress = 0)
            val backedUp = backupBeforeChange.make(profileUuid = null)
            check(backedUp || !options.rollBackAccount) { context.stringResource(MR.strings.sync_rollback_no_backup) }
        }
        if (options.rollBackAccount) {
            syncedRestore.rollingBackAccount(rollbackScope(summary, targetProfileId)) {
                restoreSummarized(uri, options, summary, targetProfileId)
            }
        } else {
            leftOutTitles = syncedRestore.onThisDevice(summary.createdAt, options.bringBackRemoved) {
                restoreSummarized(uri, options, summary, targetProfileId)
            }
        }
    }

    private suspend fun rollbackScope(summary: BackupSummary, targetProfileId: Long): RollbackScope {
        val backup = summary.metadata
        val profiles = backup.backupProfiles
        return RollbackScope(
            profileUuids = if (profiles.isEmpty()) {
                setOfNotNull(profileDatabase.getProfileById(targetProfileId)?.uuid)
            } else {
                profiles.mapTo(HashSet()) { profilesHere[it.profile.uuid] ?: it.profile.uuid }
            },
            library = summary.topLevelEntryCount > 0 || summary.profileEntryCounts.any { it > 0 },
            chapters = summary.hasChapters,
            history = summary.hasHistory,
            categories = backup.backupCategories.isNotEmpty() || profiles.any { it.categories.isNotEmpty() },
        )
    }

    private suspend fun restoreSummarized(
        uri: DocumentUri,
        options: RestoreOptions,
        summary: BackupSummary,
        targetProfileId: Long,
    ) {
        val sourceKeys = RestoredSourceKeys.of(summary, sourceIdentities)
        val backup = sourceKeys.applyTo(summary.metadata)
        // Entries are read from the file again for each profile, so no more than a chunk of them is held at once
        val entries = { profileIndex: Int? ->
            backupDecoder.decodeEntries(uri, profileIndex).onEach { sourceKeys.applyTo(it) }
        }
        val entryRestore = EntryRestoreCoordinator(
            database,
            entryRestorer,
            EntryBackupRestoreSession(EntryBackupRestoreSessionId(UUID.randomUUID().toString()), sourceKeys),
        )

        // Store source mapping for error messages
        val backupMaps = backup.backupSources
        sourceMapping = backupMaps.associate { it.sourceId to it.name }
        if (options.libraryEntries) {
            val entrySources = summary.entrySources.mapTo(HashSet(), sourceKeys::localKey)
            sourceNamesRestorer(backupMaps.filter { it.sourceId in entrySources })
        }

        if (backup.backupProfiles.isNotEmpty()) {
            coroutineScope {
                restoreFromProfilesBackup(
                    entryRestore = entryRestore,
                    backupProfiles = backup.backupProfiles
                        .mapIndexed { index, profile ->
                            RestoredProfile(profile, summary.profileEntryCounts[index]) { entries(index) }
                        }
                        .filter { options.profileUuids?.contains(it.backup.profile.uuid) ?: true },
                    backupPreferences = backup.backupPreferences,
                    backupExtensionStores = backup.backupExtensionStores,
                    backupFileExtensions = backup.backupFileExtensions,
                    options = options,
                )
            }
            return
        }

        if (options.libraryEntries) {
            restoreAmount += summary.topLevelEntryCount
        }
        if (options.categories) {
            restoreAmount += 1
        }
        if (options.appSettings) {
            restoreAmount += 1
        }
        if (options.extensionStores) {
            restoreAmount += backup.backupExtensionStores.size
        }
        if (options.sourceSettings) {
            restoreAmount += 1
        }

        coroutineScope {
            // Default category preferences and entries are matched to categories that this job creates.
            val categoriesJob = if (options.categories) {
                restoreCategories(targetProfileId, backup.backupCategories, backup.backupDefaultCategoryUpdateRules)
            } else {
                null
            }
            options.newProfileId?.let { profileDatabase.getProfileById(it) }?.let(restoredProfiles::add)
            if (options.appSettings) {
                restoreAppPreferences(
                    targetProfileId,
                    // A profile made for the backup leaves what every profile shares as it is (D051)
                    includeShared = options.newProfileId == null,
                    backup.backupPreferences,
                    backup.backupCategories.takeIf { options.categories },
                    categoriesJob,
                )
            }
            if (options.sourceSettings) {
                restoreSourcePreferences(targetProfileId, backup.backupSourcePreferences)
            }
            if (options.libraryEntries) {
                restoreEntries(
                    entryRestore,
                    targetProfileId,
                    entries(null),
                    if (options.categories) backup.backupCategories else emptyList(),
                    categoriesJob,
                )
            }
            if (options.extensionStores) {
                restoreExtensionStores(backup.backupExtensionStores).invokeOnCompletion { error ->
                    if (error == null) installFileExtensions(backup.backupFileExtensions)
                }
            }

            // TODO: optionally trigger online library update
        }
    }

    private suspend fun CoroutineScope.restoreFromProfilesBackup(
        entryRestore: EntryRestoreCoordinator,
        backupProfiles: List<RestoredProfile>,
        backupPreferences: List<BackupPreference>,
        backupExtensionStores: List<BackupExtensionStore>,
        backupFileExtensions: List<BackupFileExtension>,
        options: RestoreOptions,
    ) {
        if (options.libraryEntries) {
            restoreAmount += backupProfiles.sumOf { it.entryCount }
        }
        if (options.categories) {
            restoreAmount += backupProfiles.size
        }
        if (options.appSettings) {
            restoreAmount += backupProfiles.size
            if (backupPreferences.isNotEmpty()) {
                restoreAmount += 1
            }
        }
        if (options.sourceSettings) {
            restoreAmount += backupProfiles.size
        }
        if (options.extensionStores) {
            restoreAmount += backupExtensionStores.size
        }

        val profiles = backupProfiles.map { restoredProfile ->
            val profileBackup = restoredProfile.backup
            val profile = upsertProfile(profileBackup)

            if (options.categories) {
                categoriesRestorer(profile.id, profileBackup.categories, profileBackup.defaultCategoryUpdateRules)
                val progress = restoreProgress.incrementAndFetch()
                reportProgress(nameIn(profile, MR.strings.categories), progress)
            }

            if (options.libraryEntries) {
                restoreEntries(
                    entryRestore,
                    profile.id,
                    restoredProfile.entries(),
                    if (options.categories) profileBackup.categories else emptyList(),
                    categoriesJob = null,
                ).join()
            }
            restoredProfiles += profile
            profile to profileBackup
        }

        // After every library, as undoing a rollback that stops partway puts back the database but no settings
        for ((profile, profileBackup) in profiles) {
            if (options.appSettings) {
                preferenceRestorer.restoreAppForProfile(
                    profileId = profile.id,
                    preferences = profileBackup.preferences,
                    backupCategories = profileBackup.categories.takeIf { options.categories },
                    includeGlobalRestore = profile.id == ProfileConstants.DEFAULT_PROFILE_ID,
                    scheduleJobs = false,
                )
                val progress = restoreProgress.incrementAndFetch()
                reportProgress(nameIn(profile, MR.strings.app_settings), progress)
            }

            if (options.sourceSettings) {
                preferenceRestorer.restoreSource(profile.id, profileBackup.sourcePreferences)
                val progress = restoreProgress.incrementAndFetch()
                reportProgress(nameIn(profile, MR.strings.source_settings), progress)
            }
        }

        if (options.appSettings && backupPreferences.isNotEmpty()) {
            preferenceRestorer.restoreGlobalApp(
                preferences = backupPreferences,
                scheduleJobs = false,
            )
            val progress = restoreProgress.incrementAndFetch()
            reportProgress(context.stringResource(MR.strings.app_settings), progress)
        }

        if (options.extensionStores) {
            backupExtensionStores.forEach {
                try {
                    extensionStoreRestorer(it)
                } catch (e: Exception) {
                    errors.add(Date() to "Error Adding Store: ${it.name} : ${e.message}")
                }

                val progress = restoreProgress.incrementAndFetch()
                reportProgress(context.stringResource(MR.strings.extensionStores), progress)
            }
            installFileExtensions(backupFileExtensions)
        }

        if (options.appSettings) {
            libraryUpdateSchedule.scheduleAll()
            backupCreateSchedule.setupTask()
        }
    }

    private suspend fun upsertProfile(bundle: ProfileScopedBackup): Profile {
        val existing = profilesHere[bundle.profile.uuid]?.let { profileDatabase.getProfileByUuid(it) }
        if (existing != null) {
            profileDatabase.updateProfile(
                id = existing.id,
                name = bundle.profile.name,
                colorSeed = bundle.profile.colorSeed,
                position = bundle.profile.position,
                requiresAuth = false,
                isArchived = bundle.profile.isArchived,
            )
            if (bundle.profile.requiresAuth) {
                SecurityPreferences(profileStore.profileStore(existing.id)).useAuthenticator.set(true)
            }
            return profileDatabase.getProfileById(existing.id) ?: existing
        }

        val id = profileDatabase.insertProfile(
            uuid = bundle.profile.uuid,
            name = bundle.profile.name,
            colorSeed = bundle.profile.colorSeed,
            position = bundle.profile.position,
            requiresAuth = false,
            isArchived = bundle.profile.isArchived,
        )
        if (bundle.profile.requiresAuth) {
            SecurityPreferences(profileStore.profileStore(id)).useAuthenticator.set(true)
        }
        return requireNotNull(profileDatabase.getProfileById(id))
    }

    private fun CoroutineScope.restoreCategories(
        profileId: Long,
        backupCategories: List<BackupCategory>,
        defaultCategoryUpdateRules: BackupCategoryUpdateRules?,
    ) = launch {
        ensureActive()
        categoriesRestorer(profileId, backupCategories, defaultCategoryUpdateRules)

        val progress = restoreProgress.incrementAndFetch()
        reportProgress(context.stringResource(MR.strings.categories), progress)
    }

    @IgnorableReturnValue
    private fun CoroutineScope.restoreEntries(
        entryRestore: EntryRestoreCoordinator,
        destinationProfileId: Long,
        backupEntries: Flow<BackupEntry>,
        backupCategories: List<BackupCategory>,
        categoriesJob: Job?,
    ) = launch {
        categoriesJob?.join()
        val finalization = entryRestore.restoreEntries(
            destinationProfileId = destinationProfileId,
            backupEntries = backupEntries,
            backupCategories = backupCategories,
            onBatchFailure = { error ->
                logcat(LogPriority.WARN, error) { "Batch restore failed, retrying entry by entry" }
            },
            onEntryFailure = { entry, error ->
                val sourceName = sourceMapping[entry.source] ?: entry.source.toString()
                errors.add(Date() to "${entry.title} [$sourceName]: ${error.message}")
            },
            onProgress = { lastEntry, restoredCount ->
                val progress = restoreProgress.addAndFetch(restoredCount)
                reportProgress(lastEntry.title, progress)
            },
        )
        finalization.issues.forEach { issue ->
            errors.add(Date() to issue.description)
        }
    }

    @IgnorableReturnValue
    private fun CoroutineScope.restoreAppPreferences(
        profileId: Long,
        includeShared: Boolean,
        preferences: List<BackupPreference>,
        categories: List<BackupCategory>?,
        categoriesJob: Job?,
    ) = launch {
        ensureActive()
        categoriesJob?.join()
        preferenceRestorer.restoreAppForProfile(
            profileId = profileId,
            preferences = preferences,
            backupCategories = categories,
            includeGlobalRestore = includeShared,
            scheduleJobs = true,
        )

        val progress = restoreProgress.incrementAndFetch()
        reportProgress(context.stringResource(MR.strings.app_settings), progress)
    }

    @IgnorableReturnValue
    private fun CoroutineScope.restoreSourcePreferences(
        profileId: Long,
        preferences: List<BackupSourcePreferences>,
    ) = launch {
        ensureActive()
        preferenceRestorer.restoreSource(profileId, preferences)

        val progress = restoreProgress.incrementAndFetch()
        reportProgress(context.stringResource(MR.strings.source_settings), progress)
    }

    private fun CoroutineScope.restoreExtensionStores(
        backupExtensionStores: List<BackupExtensionStore>,
    ) = launch {
        backupExtensionStores
            .chunked(100)
            .forEach { chunk ->
                database.transaction {
                    chunk.forEach {
                        ensureActive()

                        try {
                            extensionStoreRestorer(it)
                        } catch (e: Exception) {
                            errors.add(Date() to "Error Adding Repo: ${it.name} : ${e.message}")
                        }

                        val _ = restoreProgress.incrementAndFetch()
                    }
                }
                reportProgress(context.stringResource(MR.strings.extensionStores), restoreProgress.load())
            }
    }

    /** From the stores just restored, so only once those are in. */
    private fun installFileExtensions(backupFileExtensions: List<BackupFileExtension>) {
        fileExtensions.reinstall(backupFileExtensions)
    }

    /** A profile of the backup, read without its entries, which [entries] reads again from the file. */
    private class RestoredProfile(
        val backup: ProfileScopedBackup,
        val entryCount: Int,
        val entries: () -> Flow<BackupEntry>,
    )

    private fun writeErrorLog(): File {
        try {
            if (errors.isNotEmpty()) {
                val file = workingFiles.newRestoreErrorLog().toFile()
                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())

                file.bufferedWriter().use { out ->
                    errors.forEach { (date, message) ->
                        out.write("[${sdf.format(date)}] $message\n")
                    }
                }
                return file
            }
        } catch (_: Exception) {
            // Empty
        }
        return File("")
    }
}
