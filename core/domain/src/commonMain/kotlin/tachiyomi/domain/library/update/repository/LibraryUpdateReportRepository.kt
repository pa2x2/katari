package tachiyomi.domain.library.update.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.library.update.model.EntryUpdateDecisionReason
import tachiyomi.domain.library.update.model.EntryUpdateStatus
import tachiyomi.domain.library.update.model.LibraryUpdateRun
import tachiyomi.domain.library.update.model.LibraryUpdateTrigger

/**
 * The latest library update of the active profile, unless a profile is passed, that covered the whole library, and
 * what it decided about each entry. Later updates of part of the library don't start a run of their own; their decisions replace the ones they
 * redo.
 */
interface LibraryUpdateReportRepository {
    fun subscribeLatestRun(): Flow<LibraryUpdateRun?>

    fun subscribeLatestRun(profileId: Long): Flow<LibraryUpdateRun?>

    suspend fun getLatestRun(profileId: Long): LibraryUpdateRun?

    /** Statuses decided by the latest run or by a partial update since. */
    fun subscribeLatestRunStatuses(): Flow<List<EntryUpdateStatus>>

    fun subscribeStatus(entryId: Long): Flow<EntryUpdateStatus?>

    suspend fun getStatuses(): Map<Long, EntryUpdateStatus>

    suspend fun getStatuses(profileId: Long): Map<Long, EntryUpdateStatus>

    suspend fun startRun(profileId: Long, startedAt: Long, trigger: LibraryUpdateTrigger, librarySize: Int)

    suspend fun finishRun(profileId: Long, startedAt: Long, finishedAt: Long)

    /** Counts [entries] that joined the Library while the run went on, such as seasons a source added to a merge. */
    suspend fun growRun(profileId: Long, startedAt: Long, entries: Int)

    /** Records the entries an update left out; checked entries are recorded as their checks finish. */
    suspend fun recordDecisions(decidedAt: Long, decisions: List<Decision>)

    suspend fun recordChecked(entryId: Long, decidedAt: Long, checkedAt: Long, newChapters: Int)

    /** Leaves the last check time alone, so a failed entry is retried by the next update that runs. */
    suspend fun recordFailed(entryId: Long, decidedAt: Long, error: String?)

    /**
     * Records a successful chapter refresh of a Library entry made outside library updates. It ends the entry's failure
     * streak and replaces a failed outcome with what the refresh found; any other decision stays the update's.
     */
    suspend fun recordRefreshed(entryId: Long, checkedAt: Long, newChapters: Int)

    /** Records a failed chapter refresh of a Library entry made outside library updates, as a failed update would. */
    suspend fun recordRefreshFailed(entryId: Long, failedAt: Long, error: String?)

    data class Decision(
        val entryId: Long,
        val reason: EntryUpdateDecisionReason,
        val reasonCategoryId: Long?,
    )
}
