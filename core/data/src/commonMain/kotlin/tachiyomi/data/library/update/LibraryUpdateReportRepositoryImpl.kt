package tachiyomi.data.library.update

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.data.DatabaseHandler
import tachiyomi.domain.library.update.model.EntryUpdateOutcome
import tachiyomi.domain.library.update.model.EntryUpdateStatus
import tachiyomi.domain.library.update.model.LibraryUpdateRun
import tachiyomi.domain.library.update.model.LibraryUpdateTrigger
import tachiyomi.domain.library.update.repository.LibraryUpdateReportRepository

@OptIn(ExperimentalCoroutinesApi::class)
@Inject
@SingleIn(AppScope::class)
class LibraryUpdateReportRepositoryImpl(
    private val handler: DatabaseHandler,
    private val profileProvider: ActiveProfileProvider,
) : LibraryUpdateReportRepository {

    override fun subscribeLatestRun(): Flow<LibraryUpdateRun?> {
        return profileProvider.activeProfileIdFlow.flatMapLatest(::subscribeLatestRun)
    }

    override fun subscribeLatestRun(profileId: Long): Flow<LibraryUpdateRun?> {
        return handler.subscribeToOneOrNull { library_update_runsQueries.getByProfile(profileId, ::libraryUpdateRun) }
    }

    override suspend fun getLatestRun(profileId: Long): LibraryUpdateRun? {
        return handler.awaitOneOrNull { library_update_runsQueries.getByProfile(profileId, ::libraryUpdateRun) }
    }

    override fun subscribeLatestRunStatuses(): Flow<List<EntryUpdateStatus>> {
        return profileProvider.activeProfileIdFlow.flatMapLatest { profileId ->
            subscribeLatestRun(profileId)
                .flatMapLatest { run ->
                    if (run == null) {
                        flowOf(emptyList())
                    } else {
                        handler.subscribeToList {
                            entry_update_statusQueries.getDecidedSince(profileId, run.startedAt, ::entryUpdateStatus)
                        }
                    }
                }
        }
    }

    override fun subscribeStatus(entryId: Long): Flow<EntryUpdateStatus?> {
        return handler
            .subscribeToOneOrNull { entry_update_statusQueries.getByEntryId(entryId, ::entryUpdateStatus) }
            // An update writes one status after another, and each write reads this one again
            .distinctUntilChanged()
    }

    override suspend fun getStatuses(): Map<Long, EntryUpdateStatus> {
        return getStatuses(profileProvider.activeProfileId)
    }

    override suspend fun getStatuses(profileId: Long): Map<Long, EntryUpdateStatus> {
        return handler.awaitList { entry_update_statusQueries.getByProfile(profileId, ::entryUpdateStatus) }
            .associateBy(EntryUpdateStatus::entryId)
    }

    override suspend fun startRun(profileId: Long, startedAt: Long, trigger: LibraryUpdateTrigger, librarySize: Int) {
        handler.await {
            library_update_runsQueries.start(
                profileId = profileId,
                startedAt = startedAt,
                trigger = trigger.name.lowercase(),
                librarySize = librarySize.toLong(),
            )
        }
    }

    override suspend fun finishRun(profileId: Long, startedAt: Long, finishedAt: Long) {
        handler.await {
            library_update_runsQueries.finish(
                finishedAt = finishedAt,
                profileId = profileId,
                startedAt = startedAt,
            )
        }
    }

    override suspend fun growRun(profileId: Long, startedAt: Long, entries: Int) {
        handler.await {
            library_update_runsQueries.grow(
                entries = entries.toLong(),
                profileId = profileId,
                startedAt = startedAt,
            )
        }
    }

    override suspend fun recordDecisions(decidedAt: Long, decisions: List<LibraryUpdateReportRepository.Decision>) {
        handler.await(inTransaction = true) {
            decisions.forEach { decision ->
                entry_update_statusQueries.upsertDecision(
                    entryId = decision.entryId,
                    decidedAt = decidedAt,
                    outcome = decision.reason.outcome.name.lowercase(),
                    reason = decision.reason.name.lowercase(),
                    reasonCategoryId = decision.reasonCategoryId,
                )
            }
        }
    }

    override suspend fun recordChecked(entryId: Long, decidedAt: Long, checkedAt: Long, newChapters: Int) {
        handler.await {
            entry_update_statusQueries.recordChecked(
                entryId = entryId,
                decidedAt = decidedAt,
                outcome = checkedOutcome(newChapters).name.lowercase(),
                newChapters = newChapters.toLong(),
                checkedAt = checkedAt,
            )
        }
    }

    override suspend fun recordFailed(entryId: Long, decidedAt: Long, error: String?) {
        handler.await {
            entry_update_statusQueries.recordFailed(
                entryId = entryId,
                decidedAt = decidedAt,
                error = error,
            )
        }
    }

    override suspend fun recordRefreshed(entryId: Long, checkedAt: Long, newChapters: Int) {
        handler.await {
            entry_update_statusQueries.recordRefreshed(
                entryId = entryId,
                checkedAt = checkedAt,
                checkedOutcome = checkedOutcome(newChapters).name.lowercase(),
                newChapters = newChapters.toLong(),
            )
        }
    }

    override suspend fun recordRefreshFailed(entryId: Long, failedAt: Long, error: String?) {
        handler.await {
            entry_update_statusQueries.recordRefreshFailed(entryId = entryId, failedAt = failedAt, error = error)
        }
    }

    private fun checkedOutcome(newChapters: Int): EntryUpdateOutcome {
        return if (newChapters > 0) EntryUpdateOutcome.NEW_CHAPTERS else EntryUpdateOutcome.NO_CHANGES
    }
}
