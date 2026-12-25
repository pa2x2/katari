package tachiyomi.data.entry

import app.cash.sqldelight.Query
import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import logcat.LogPriority
import tachiyomi.core.common.util.lang.toLong
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.data.Database
import tachiyomi.data.DatabaseHandler
import tachiyomi.data.query.chunkedForSqlQuery
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryChapterCounts
import tachiyomi.domain.entry.model.EntryChapterSummary
import tachiyomi.domain.entry.model.RenamedChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository

@OptIn(ExperimentalCoroutinesApi::class)
@Inject
@SingleIn(AppScope::class)
class EntryChapterRepositoryImpl(
    private val handler: DatabaseHandler,
    private val profileProvider: ActiveProfileProvider,
) : EntryChapterRepository {

    override suspend fun getChapterById(id: Long): EntryChapter? {
        return handler.awaitOneOrNull {
            chaptersQueries.getChapterById(id, EntryMapper::mapChapter)
        }
    }

    override fun getChaptersByEntryId(entryId: Long): Flow<List<EntryChapter>> {
        return handler.subscribeToList {
            chaptersQueries.getChaptersByEntryId(entryId, 0, EntryMapper::mapChapter)
        }
    }

    override fun getChaptersByEntryIds(entryIds: List<Long>): Flow<List<EntryChapter>> {
        return observeByEntryIds(entryIds) { entryIdChunk ->
            chaptersQueries.getChaptersByEntryIds(entryIdChunk, 0, EntryMapper::mapChapter)
        }
    }

    override fun getChapterCountsByEntryIds(entryIds: List<Long>): Flow<Map<Long, EntryChapterCounts>> {
        return observeByEntryIds(entryIds) { entryIdChunk ->
            chaptersQueries.getChapterCountsByEntryIds(entryIdChunk) { entryId, total, read, bookmarked, latestUpload ->
                entryId to EntryChapterCounts(
                    total = total,
                    read = read,
                    bookmarked = bookmarked,
                    latestUpload = latestUpload,
                )
            }
        }.map(List<Pair<Long, EntryChapterCounts>>::toMap)
    }

    override fun getLatestReleasesByEntryIds(entryIds: List<Long>): Flow<Map<Long, Long>> {
        return observeByEntryIds(entryIds) { entryIdChunk ->
            chaptersQueries.getLatestReleasesByEntryIds(entryIdChunk) { entryId, releasedAt -> entryId to releasedAt }
        }.map(List<Pair<Long, Long>>::toMap)
    }

    /**
     * Observes [query] over [entryIds] as one list. When the IDs don't fit one query, every chunk is read again in one
     * transaction on each chapter change, so a list never mixes chunks from before and after it.
     */
    private fun <T : Any> observeByEntryIds(
        entryIds: List<Long>,
        query: Database.(List<Long>) -> Query<T>,
    ): Flow<List<T>> {
        if (entryIds.isEmpty()) return flowOf(emptyList())
        val entryIdChunks = entryIds.distinct().chunkedForSqlQuery()
        if (entryIdChunks.size == 1) {
            return handler.subscribeToList { query(entryIdChunks.single()) }
        }
        return handler.subscribeToList {
            chaptersQueries.shownChaptersInvalidation()
        }.map { Unit }
            .mapLatest {
                handler.await(inTransaction = true) {
                    entryIdChunks.flatMap { entryIdChunk -> query(entryIdChunk).awaitAsList() }
                }
            }
    }

    override suspend fun getContinueCandidatesByEntryIds(entryIds: Collection<Long>): List<EntryChapter> {
        return entryIds.distinct().chunkedForSqlQuery().flatMap { chunk ->
            handler.awaitList { chaptersQueries.getContinueCandidatesByEntryIds(chunk, EntryMapper::mapChapter) }
        }
    }

    override suspend fun getContinueAvailabilityCandidatesByEntryIds(entryIds: Collection<Long>): List<EntryChapter> {
        return entryIds.distinct().chunkedForSqlQuery().flatMap { chunk ->
            handler.awaitList {
                chaptersQueries.getContinueAvailabilityCandidatesByEntryIds(chunk, EntryMapper::mapChapter)
            }
        }
    }

    override suspend fun getChaptersByEntryIdAwait(entryId: Long, leaveOutHidden: Boolean): List<EntryChapter> {
        return handler.awaitList {
            chaptersQueries.getChaptersByEntryId(
                entryId,
                leaveOutHidden.toLong(),
                EntryMapper::mapChapter,
            )
        }
    }

    override suspend fun getChaptersByEntryIdsAwait(
        entryIds: Collection<Long>,
        leaveOutHidden: Boolean,
    ): List<EntryChapter> {
        return entryIds.distinct().chunkedForSqlQuery().flatMap { chunk ->
            handler.awaitList {
                chaptersQueries.getChaptersByEntryIds(chunk, leaveOutHidden.toLong(), EntryMapper::mapChapter)
            }
        }
    }

    override suspend fun getChaptersFetchedSince(entryIds: Collection<Long>, since: Long): List<EntryChapter> {
        return entryIds.distinct().chunkedForSqlQuery().flatMap { chunk ->
            handler.awaitList { chaptersQueries.getChaptersFetchedSince(chunk, since, EntryMapper::mapChapter) }
        }
    }

    override suspend fun getChapterSummaryByEntryId(entryId: Long): EntryChapterSummary {
        return handler.awaitOne {
            chaptersQueries.getChapterSummaryByEntryId(entryId) { total, latestChapterNumber ->
                EntryChapterSummary(chapterCount = total, latestChapterNumber = latestChapterNumber)
            }
        }
    }

    override suspend fun getRecentRead(offset: Int, limit: Int): List<EntryChapter> {
        // The unified schema does not have a dedicated recent-read query yet.
        // Return recently fetched chapters as a reasonable fallback.
        return handler.awaitList {
            chaptersQueries.getChaptersByEntryId(-1, 0, EntryMapper::mapChapter)
        }
    }

    override suspend fun getBookmarkedChaptersByEntryId(entryId: Long): List<EntryChapter> {
        return handler.awaitList {
            chaptersQueries.getBookmarkedChaptersByEntryId(entryId, EntryMapper::mapChapter)
        }
    }

    override suspend fun insert(chapter: EntryChapter): Long {
        return handler.await(inTransaction = true) {
            chaptersQueries.insertReturningId(
                entryId = chapter.entryId,
                url = chapter.url,
                name = chapter.name,
                scanlators = chapter.scanlators,
                read = chapter.read,
                bookmark = chapter.bookmark,
                chapterNumber = chapter.chapterNumber,
                sourceOrder = chapter.sourceOrder,
                dateFetch = chapter.dateFetch,
                dateUpload = chapter.dateUpload,
                memo = chapter.memo,
                summary = chapter.summary,
                previewUrl = chapter.previewUrl,
                previewAspectRatio = chapter.previewAspectRatio,
                kind = chapter.kind.code.toLong(),
                groupKey = chapter.groupKey,
                groupPosition = chapter.groupPosition?.toLong(),
                dateText = chapter.dateText,
                hasMusic = chapter.hasMusic,
                access = chapter.access.toColumn(),
                unlockAt = chapter.access.unlockAtColumn,
                note = chapter.note,
                numberText = chapter.numberText,
                language = chapter.language,
                views = chapter.counts.views,
                likes = chapter.counts.likes,
            ).awaitAsOne()
        }
    }

    override suspend fun insertOrUpdate(chapters: List<EntryChapter>): List<EntryChapter> {
        return try {
            handler.await(inTransaction = true) {
                chapters.map { insertOrUpdateChapter(it) }
            }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            emptyList()
        }
    }

    override suspend fun update(chapter: EntryChapter): Boolean {
        return updateAll(listOf(chapter))
    }

    override suspend fun updateAll(chapters: List<EntryChapter>): Boolean {
        return try {
            handler.await(inTransaction = true) {
                chapters.forEach { updateChapter(it, chapterId = it.id) }
            }
            true
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            false
        }
    }

    override suspend fun noteMarkedRead(chapterIds: Collection<Long>) {
        handler.await(inTransaction = true) {
            chapterIds.distinct().chunkedForSqlQuery().forEach { chunk -> chapters_marked_readQueries.insert(chunk) }
        }
    }

    override suspend fun delete(id: Long): Boolean {
        return try {
            handler.await { chaptersQueries.removeChaptersWithIds(listOf(id)) }
            true
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            false
        }
    }

    override suspend fun deleteByEntryId(entryId: Long): Boolean {
        return try {
            handler.await {
                chaptersQueries.getChaptersByEntryId(entryId, 0).awaitAsList()
                    .map { it._id }
                    .let { chaptersQueries.removeChaptersWithIds(it) }
            }
            true
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            false
        }
    }

    override suspend fun updateCounts(chapters: List<EntryChapter>) {
        handler.await(inTransaction = true) {
            chapters.forEach { chaptersQueries.updateCounts(it.counts.views, it.counts.likes, it.id) }
        }
    }

    override suspend fun applySourceSync(
        removedIds: List<Long>,
        updated: List<EntryChapter>,
        inserted: List<EntryChapter>,
        listedIds: Collection<Long>,
        afterUpdates: suspend () -> Unit,
        afterInserts: suspend (List<EntryChapter>) -> Unit,
    ): List<EntryChapter> {
        return handler.await(inTransaction = true) {
            removedIds.chunkedForSqlQuery().forEach { chaptersQueries.removeChaptersWithIds(it) }
            updated.forEach { updateChapterFromSource(it, chapterId = it.id) }
            afterUpdates()
            val saved = inserted.map { insertOrUpdateChapter(it) }
            // An inserted chapter stored already by its URL, as one sync created, is rewritten from the source too
            (listedIds + saved.map(EntryChapter::id)).chunkedForSqlQuery().forEach {
                chapters_placeholder_detailsQueries.listedBySource(it)
            }
            afterInserts(saved)
            saved
        }
    }

    private suspend fun Database.insertOrUpdateChapter(chapter: EntryChapter): EntryChapter {
        val existing = chapter.id.takeIf { it > 0 }
            ?.let { chaptersQueries.getChapterById(it, EntryMapper::mapChapter).awaitAsOneOrNull() }
            ?: chaptersQueries.getChapterByUrlAndEntryId(chapter.url, chapter.entryId)
                .awaitAsOneOrNull()
                ?.let(EntryMapper::mapChapter)
        if (existing != null) {
            updateChapterFromSource(chapter, chapterId = existing.id)
            return chapter.copy(id = existing.id)
        }
        val id = chaptersQueries.insertReturningId(
            entryId = chapter.entryId,
            url = chapter.url,
            name = chapter.name,
            scanlators = chapter.scanlators,
            read = chapter.read,
            bookmark = chapter.bookmark,
            chapterNumber = chapter.chapterNumber,
            sourceOrder = chapter.sourceOrder,
            dateFetch = chapter.dateFetch,
            dateUpload = chapter.dateUpload,
            memo = chapter.memo,
            summary = chapter.summary,
            previewUrl = chapter.previewUrl,
            previewAspectRatio = chapter.previewAspectRatio,
            kind = chapter.kind.code.toLong(),
            groupKey = chapter.groupKey,
            groupPosition = chapter.groupPosition?.toLong(),
            dateText = chapter.dateText,
            hasMusic = chapter.hasMusic,
            access = chapter.access.toColumn(),
            unlockAt = chapter.access.unlockAtColumn,
            note = chapter.note,
            numberText = chapter.numberText,
            language = chapter.language,
            views = chapter.counts.views,
            likes = chapter.counts.likes,
        ).awaitAsOne()
        return chapter.copy(id = id)
    }

    private suspend fun Database.updateChapter(chapter: EntryChapter, chapterId: Long) {
        chaptersQueries.update(
            entryId = chapter.entryId,
            url = chapter.url,
            name = chapter.name,
            read = chapter.read,
            bookmark = chapter.bookmark,
            chapterNumber = chapter.chapterNumber,
            sourceOrder = chapter.sourceOrder,
            dateFetch = chapter.dateFetch,
            dateUpload = chapter.dateUpload,
            memo = chapter.memo,
            chapterId = chapterId,
        )
    }

    /**
     * Also writes the fields that follow the source, clearing those it no longer sends. Only source refreshes and
     * restores come here: state changes go through [updateChapter], so a chapter built without them (such as the
     * manga reader's legacy chapter) can't wipe them.
     */
    private suspend fun Database.updateChapterFromSource(chapter: EntryChapter, chapterId: Long) {
        // Before updateChapter, which would otherwise record a new name and URL as a rename of their own
        chaptersQueries.updateSourceMetadata(
            name = chapter.name,
            url = chapter.url,
            scanlators = chapter.scanlators,
            summary = chapter.summary,
            previewUrl = chapter.previewUrl,
            previewAspectRatio = chapter.previewAspectRatio,
            kind = chapter.kind.code.toLong(),
            groupKey = chapter.groupKey,
            groupPosition = chapter.groupPosition?.toLong(),
            dateText = chapter.dateText,
            hasMusic = chapter.hasMusic,
            access = chapter.access.toColumn(),
            unlockAt = chapter.access.unlockAtColumn,
            note = chapter.note,
            numberText = chapter.numberText,
            language = chapter.language,
            views = chapter.counts.views,
            likes = chapter.counts.likes,
            chapterId = chapterId,
        )
        updateChapter(chapter, chapterId)
    }

    override suspend fun getChapterByUrlAndEntryId(url: String, entryId: Long): EntryChapter? {
        return handler.awaitOneOrNull {
            chaptersQueries.getChapterByUrlAndEntryId(url, entryId, EntryMapper::mapChapter)
        }
    }

    override fun subscribeRenamedChapters(): Flow<List<RenamedChapter>> {
        return handler.subscribeToList {
            chapters_renamedQueries.pending { id, chapterId, entryId, profileId, name, scanlators, url ->
                RenamedChapter(
                    id = id,
                    chapterId = chapterId,
                    entryId = entryId,
                    profileId = profileId,
                    formerName = name,
                    formerScanlators = scanlators,
                    formerUrl = url,
                )
            }
        }
    }

    override suspend fun removeRenamedChapters(ids: Collection<Long>) {
        handler.await(inTransaction = true) {
            ids.distinct().chunkedForSqlQuery().forEach { chunk -> chapters_renamedQueries.remove(chunk) }
        }
    }

    override fun subscribeLibraryUnlockTimes(): Flow<Map<Long, List<Long>>> {
        return handler.subscribeToList { chaptersQueries.libraryUnlockTimes() }
            .map { rows -> rows.groupBy(keySelector = { it.profile_id }, valueTransform = { it.unlock_at }) }
    }

    override suspend fun getEntryIdsUnlockedSinceChecked(profileId: Long, now: Long): List<Long> {
        return handler.awaitList { chaptersQueries.entriesUnlockedSinceChecked(profileId, now) }
    }
}
