package eu.kanade.tachiyomi.data.library.queue

import app.katari.profiles.core.ProfileDatabase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.library.LibraryUpdateInput
import eu.kanade.tachiyomi.data.library.LibraryUpdateRun
import eu.kanade.tachiyomi.data.library.LibraryUpdateSelectionFile
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.preference.SourcePreferenceProfile
import tachiyomi.core.common.util.lang.withNonCancellableContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entry.model.ScheduledUnlock
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.library.service.LibraryUpdateQueue
import tachiyomi.domain.library.update.model.LibraryUpdateProgress
import tachiyomi.domain.library.update.model.LibraryUpdateResult
import tachiyomi.domain.library.update.model.LibraryUpdateStart
import tachiyomi.domain.library.update.model.LibraryUpdateState
import tachiyomi.domain.work.WorkOutcome
import kotlin.time.Clock

/**
 * The [LibraryUpdateQueue] as one [LibraryUpdateWorkChain]: a new update goes behind every other, so profiles update
 * one after another, and a profile that already has an update running or waiting gets no second one.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class WorkChainLibraryUpdateQueue(
    private val chain: LibraryUpdateWorkChain,
    private val runFactory: LibraryUpdateRun.Factory,
    private val selectionFile: LibraryUpdateSelectionFile,
    private val profileDatabase: ProfileDatabase,
    private val activeProfileProvider: ActiveProfileProvider,
    private val chapterRepository: EntryChapterRepository,
) : LibraryUpdateQueue {
    override val isOffered: Boolean = true

    /** What the last update of each profile that ended in this process did. */
    private val results = MutableStateFlow<Map<Long, LibraryUpdateResult>>(emptyMap())

    // Between reading the chain and adding to it, another start could add the same profile's update.
    private val enqueueLock = Mutex()

    override suspend fun startNow(category: Category?, sourceId: Long?, entryType: EntryType?): LibraryUpdateStart {
        return enqueue(
            LibraryUpdateInput(
                profileId = activeProfileProvider.activeProfileId,
                categoryId = category?.id,
                sourceId = sourceId,
                entryType = entryType,
            ),
        )
    }

    override suspend fun startSelection(entryIds: Collection<Long>): LibraryUpdateStart {
        return enqueueSelection(activeProfileProvider.activeProfileId, entryIds)
    }

    override suspend fun startSkippedOfLatest(): LibraryUpdateStart {
        return enqueue(LibraryUpdateInput(profileId = activeProfileProvider.activeProfileId, skippedOfLatest = true))
    }

    override suspend fun startAutomatic(profileId: Long) {
        if (enqueue(LibraryUpdateInput(profileId = profileId, automatic = true)) == LibraryUpdateStart.AlreadyQueued) {
            logcat(LogPriority.INFO) {
                "Skipping automatic library update of profile $profileId, one is already queued"
            }
        }
    }

    override suspend fun startUnlockCheck(profileId: Long): WorkOutcome {
        val now = Clock.System.now().toEpochMilliseconds()
        val entryIds = chapterRepository.subscribeLibraryScheduledUnlocks().first()
            .filter { it.profileId == profileId && it.checkAt <= now }
            .mapTo(mutableSetOf(), ScheduledUnlock::entryId)
        if (entryIds.isEmpty()) return WorkOutcome.Done
        if (enqueueSelection(profileId, entryIds) == LibraryUpdateStart.AlreadyQueued) {
            logcat(LogPriority.INFO) { "Putting off unlock check of profile $profileId, an update is already queued" }
            return WorkOutcome.RetryLater
        }
        return WorkOutcome.Done
    }

    override suspend fun stop() {
        stop(activeProfileProvider.activeProfileId)
    }

    override suspend fun stop(profileId: Long) {
        chain.currentUpdates()
            .filter { it.profileId == profileId }
            .forEach { chain.remove(it) }
    }

    override fun stateFlow(profileId: Long): Flow<LibraryUpdateState?> {
        return chain.updates
            .map { updates ->
                val own = updates.firstOrNull { it.profileId == profileId } ?: return@map null
                if (own.isRunning) {
                    own.progress?.let(LibraryUpdateState::Running)
                } else {
                    updates.firstOrNull(ChainedLibraryUpdate::isRunning)
                        ?.profileId
                        ?.let { profileName(it) }
                        ?.let(LibraryUpdateState::Waiting)
                }
            }
            .distinctUntilChanged()
    }

    override suspend fun awaitResult(updateId: String): LibraryUpdateResult {
        return combine(activeProfileProvider.activeProfileIdFlow, results) { profileId, results -> results[profileId] }
            .filterNotNull()
            .first { it.updateId == updateId }
    }

    /**
     * Runs the chain's update [id] of [input], telling [onProgress] how far it got and calling [onScoped] once it knows
     * what it covers.
     */
    suspend fun runUpdate(
        id: String,
        input: LibraryUpdateInput,
        onProgress: suspend (LibraryUpdateProgress) -> Unit,
        onScoped: suspend () -> Unit,
    ) {
        // Extensions read logins and API keys from this profile's source preferences, not the active profile's.
        withContext(SourcePreferenceProfile.of(input.profileId)) {
            val run = runFactory.create(input, onProgress)
            try {
                run.run(nextInQueue = nextProfileFlow(id), onScoped = onScoped)
            } finally {
                withNonCancellableContext {
                    val result = run.result(id)
                    results.update { it + (input.profileId to result) }
                }
            }
        }
    }

    /** Profile of the update that starts after the update [running], or null when none waits. */
    private fun nextProfileFlow(running: String): Flow<Long?> {
        return chain.updates
            .map { updates ->
                updates.filter { it.id != running }.minByOrNull(ChainedLibraryUpdate::queuedAt)?.profileId
            }
            .distinctUntilChanged()
    }

    private suspend fun enqueueSelection(profileId: Long, entryIds: Collection<Long>): LibraryUpdateStart {
        // Checked before writing the selection, which a large library makes worth skipping.
        if (chain.currentUpdates().any { it.profileId == profileId }) return LibraryUpdateStart.AlreadyQueued
        val selectionName = selectionFile.write(entryIds)
        return enqueue(LibraryUpdateInput(profileId = profileId, selectionName = selectionName))
            .also { start ->
                if (start == LibraryUpdateStart.AlreadyQueued) selectionFile.delete(selectionName)
            }
    }

    private suspend fun enqueue(input: LibraryUpdateInput): LibraryUpdateStart = enqueueLock.withLock {
        val pending = chain.currentUpdates()
        if (pending.any { it.profileId == input.profileId }) return LibraryUpdateStart.AlreadyQueued
        val id = chain.append(input)
        pending.maxByOrNull(ChainedLibraryUpdate::queuedAt)
            ?.profileId
            ?.let { profileName(it) }
            ?.let { LibraryUpdateStart.Queued(id, aheadProfileName = it) }
            ?: LibraryUpdateStart.Started(id)
    }

    private suspend fun profileName(profileId: Long): String? {
        return profileDatabase.getProfileById(profileId)?.name
    }
}
