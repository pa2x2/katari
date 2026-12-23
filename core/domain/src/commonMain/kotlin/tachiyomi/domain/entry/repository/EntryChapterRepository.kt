package tachiyomi.domain.entry.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryChapterCounts
import tachiyomi.domain.entry.model.EntryChapterSummary
import tachiyomi.domain.entry.model.RenamedChapter

interface EntryChapterRepository {

    suspend fun getChapterById(id: Long): EntryChapter?

    fun getChaptersByEntryId(entryId: Long): Flow<List<EntryChapter>>

    fun getChaptersByEntryIds(entryIds: List<Long>): Flow<List<EntryChapter>>

    /** The chapter counts of those of [entryIds] that have chapters, by entry ID. */
    fun getChapterCountsByEntryIds(entryIds: List<Long>): Flow<Map<Long, EntryChapterCounts>>

    /**
     * When the newest shown chapter of those of [entryIds] that have chapters came out, in epoch milliseconds by entry
     * ID; when it was found, for an entry whose source gives no upload dates.
     */
    fun getLatestReleasesByEntryIds(entryIds: List<Long>): Flow<Map<Long, Long>>

    /**
     * The chapters of [entryIds] that Continue can land on: the unread ones, and the read ones with unfinished progress,
     * that no excluded scanlators or hidden language leave out.
     */
    suspend fun getContinueCandidatesByEntryIds(entryIds: Collection<Long>): List<EntryChapter>

    /**
     * Those of [getContinueCandidatesByEntryIds] that tell whether Continue has a chapter in a title whose list shows
     * every chapter: the ones with progress, and the first of the unread ones without any, which stands for the rest.
     */
    suspend fun getContinueAvailabilityCandidatesByEntryIds(entryIds: Collection<Long>): List<EntryChapter>

    suspend fun getChaptersByEntryIdAwait(entryId: Long, leaveOutHidden: Boolean = false): List<EntryChapter>

    /**
     * Every chapter of [entryIds], or with [leaveOutHidden] those no excluded scanlators or hidden language leave
     * out, in each entry's [getChaptersByEntryIdAwait] order.
     */
    suspend fun getChaptersByEntryIdsAwait(
        entryIds: Collection<Long>,
        leaveOutHidden: Boolean = false,
    ): List<EntryChapter>

    /** The chapters of [entryIds] first fetched at or after [since], each entry's newest first as its source lists them. */
    suspend fun getChaptersFetchedSince(entryIds: Collection<Long>, since: Long): List<EntryChapter>

    suspend fun getChapterSummaryByEntryId(entryId: Long): EntryChapterSummary

    suspend fun getRecentRead(
        offset: Int = 0,
        limit: Int = 0,
    ): List<EntryChapter>

    suspend fun getBookmarkedChaptersByEntryId(entryId: Long): List<EntryChapter>

    suspend fun insert(chapter: EntryChapter): Long

    /** Writes whole chapters, including the summary, preview, kind and group that follow the source. */
    suspend fun insertOrUpdate(chapters: List<EntryChapter>): List<EntryChapter>

    /** Leaves the stored summary, preview, kind and group alone; only a source sync or [insertOrUpdate] changes them. */
    suspend fun update(chapter: EntryChapter): Boolean

    suspend fun updateAll(chapters: List<EntryChapter>): Boolean

    /** Writes the chapters' [EntryChapter.counts] alone, which move at nearly every refresh of a busy source. */
    suspend fun updateCounts(chapters: List<EntryChapter>)

    /** Notes that the read ones of [chapterIds] are read because the person marked them, not by reading them. */
    suspend fun noteMarkedRead(chapterIds: Collection<Long>)

    suspend fun delete(id: Long): Boolean

    suspend fun deleteByEntryId(entryId: Long): Boolean

    /**
     * Writes a source sync's chapter changes in one transaction, so a failed sync leaves the chapters as they were.
     * [afterUpdates] runs inside that transaction once [updated] is written, and [afterInserts] once [inserted] is,
     * with their ids; repository writes made from either join the transaction. [listedIds] are the stored chapters the
     * source listed, which then hold its own source details, whether or not [updated] rewrites them.
     *
     * @return [inserted] with their database ids.
     */
    suspend fun applySourceSync(
        removedIds: List<Long>,
        updated: List<EntryChapter>,
        inserted: List<EntryChapter>,
        listedIds: Collection<Long>,
        afterUpdates: suspend () -> Unit = {},
        afterInserts: suspend (List<EntryChapter>) -> Unit = {},
    ): List<EntryChapter>

    suspend fun getChapterByUrlAndEntryId(url: String, entryId: Long): EntryChapter?

    /** The renames whose downloads are still to be moved, oldest first, emitted again whenever a chapter is renamed. */
    fun subscribeRenamedChapters(): Flow<List<RenamedChapter>>

    suspend fun removeRenamedChapters(ids: Collection<Long>)

    /**
     * When the library's chapters that are scheduled at their source open, in milliseconds since the epoch, by profile;
     * emitted again as chapters and the library change.
     */
    fun subscribeLibraryUnlockTimes(): Flow<Map<Long, List<Long>>>

    /** [profileId]'s series with a scheduled chapter that opened by [now] and that weren't checked since it did. */
    suspend fun getEntryIdsUnlockedSinceChecked(profileId: Long, now: Long): List<Long>
}
