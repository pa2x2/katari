package tachiyomi.data.entry

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import tachiyomi.data.Database
import tachiyomi.data.DatabaseHandler
import tachiyomi.data.query.chunkedForSqlQuery
import tachiyomi.domain.entry.model.EntryChapterProgressSummary
import tachiyomi.domain.entry.model.EntryProgressKindTotals
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.repository.EntryProgressRepository

@Inject
@SingleIn(AppScope::class)
class EntryProgressRepositoryImpl(
    private val handler: DatabaseHandler,
) : EntryProgressRepository {
    override suspend fun get(entryId: Long, contentKey: String, resourceKey: String): EntryProgressState? {
        return handler.awaitOneOrNull {
            entry_progress_stateQueries.getByKey(
                entryId = entryId,
                contentKey = contentKey,
                resourceKey = resourceKey,
                mapper = EntryProgressStateMapper::mapState,
            )
        }
    }

    override suspend fun getByEntryId(entryId: Long): List<EntryProgressState> {
        return handler.awaitList {
            entry_progress_stateQueries.getByEntryId(entryId, EntryProgressStateMapper::mapState)
        }
    }

    override suspend fun getByEntryIds(entryIds: Set<Long>): List<EntryProgressState> {
        if (entryIds.isEmpty()) return emptyList()
        return entryIds.sorted().chunkedForSqlQuery().flatMap { chunk ->
            handler.awaitList {
                entry_progress_stateQueries.getByEntryIds(chunk, EntryProgressStateMapper::mapState)
            }
        }
    }

    override suspend fun getChapterProgressSummaries(entryIds: Set<Long>): Map<Long, EntryChapterProgressSummary> {
        if (entryIds.isEmpty()) return emptyMap()
        val chunks = entryIds.sorted().chunkedForSqlQuery()
        val unfinished = chunks.flatMap { chunk ->
            handler.awaitList {
                entry_progress_stateQueries.getUnfinishedChapterProgressByEntryIds(
                    chunk,
                    EntryProgressStateMapper::mapState,
                )
            }
        }.groupBy(EntryProgressState::entryId)
        val totals = chunks.flatMap { chunk ->
            handler.awaitList {
                entry_progress_stateQueries.getChapterProgressTotalsByEntryIds(chunk) {
                        entryId,
                        locatorKind,
                        maxPosition,
                        anyLocator,
                        lastLocatorUpdatedAt,
                        lastCompletionUpdatedAt,
                    ->
                    entryId to EntryProgressKindTotals(
                        locatorKind = locatorKind,
                        maxPosition = maxPosition,
                        anyLocator = anyLocator,
                        lastLocatorUpdatedAt = lastLocatorUpdatedAt,
                        lastCompletionUpdatedAt = lastCompletionUpdatedAt,
                    )
                }
            }
        }.groupBy({ it.first }, { it.second })
        return totals.mapValues { (entryId, kindTotals) ->
            EntryChapterProgressSummary(unfinished = unfinished[entryId].orEmpty(), totals = kindTotals)
        }
    }

    override suspend fun getByChapterIds(chapterIds: Collection<Long>): List<EntryProgressState> {
        return chapterIds.distinct().chunkedForSqlQuery().flatMap { chunk ->
            handler.awaitList {
                entry_progress_stateQueries.getByChapterIds(chunk, EntryProgressStateMapper::mapState)
            }
        }
    }

    override fun getByEntryIdAsFlow(entryId: Long): Flow<List<EntryProgressState>> {
        return handler.subscribeToList {
            entry_progress_stateQueries.getByEntryId(entryId, EntryProgressStateMapper::mapState)
        }
    }

    override fun getByChapterIdAsFlow(chapterId: Long): Flow<List<EntryProgressState>> {
        return handler.subscribeToList {
            entry_progress_stateQueries.getByChapterId(chapterId, EntryProgressStateMapper::mapState)
        }
    }

    override suspend fun upsert(state: EntryProgressState) {
        handler.await {
            upsertProgress(state)
        }
    }

    override suspend fun upsertAndSyncChild(state: EntryProgressState) {
        handler.await(inTransaction = true) {
            upsertProgress(state)
            syncChildCompletion(state)
        }
    }

    override suspend fun merge(state: EntryProgressState): EntryProgressState {
        return handler.await(inTransaction = true) {
            mergeProgress(state)
        }
    }

    override suspend fun mergeAndSyncChild(state: EntryProgressState): EntryProgressState {
        return handler.await(inTransaction = true) {
            val merged = mergeProgress(state)
            syncChildCompletion(merged)
            merged
        }
    }

    override suspend fun editAndSyncChild(edit: EntryProgressState): EntryProgressState {
        return handler.await(inTransaction = true) {
            val current = entry_progress_stateQueries.getByKey(
                entryId = edit.entryId,
                contentKey = edit.contentKey,
                resourceKey = edit.resourceKey,
                mapper = EntryProgressStateMapper::mapState,
            ).awaitAsOneOrNull()
            val edited = current?.withEdit(edit) ?: edit
            upsertProgress(edited)
            syncChildCompletion(edited)
            edited
        }
    }

    override suspend fun rekey(
        entryId: Long,
        chapterId: Long?,
        oldContentKey: String,
        oldResourceKey: String,
        newContentKey: String,
        newResourceKey: String,
    ) {
        if (oldContentKey == newContentKey && oldResourceKey == newResourceKey) return
        handler.await(inTransaction = true) {
            val old = entry_progress_stateQueries.getByKey(
                entryId,
                oldContentKey,
                oldResourceKey,
                EntryProgressStateMapper::mapState,
            ).awaitAsOneOrNull() ?: return@await
            val moved = old.copy(
                chapterId = chapterId ?: old.chapterId,
                contentKey = newContentKey,
                resourceKey = newResourceKey,
            )
            val existing = entry_progress_stateQueries.getByKey(
                entryId,
                newContentKey,
                newResourceKey,
                EntryProgressStateMapper::mapState,
            ).awaitAsOneOrNull()
            if (existing == null) {
                // In its own row, which sync sees as the position moving rather than one deleted and another started
                entry_progress_stateQueries.moveKey(
                    chapterId = chapterId,
                    newContentKey = newContentKey,
                    newResourceKey = newResourceKey,
                    entryId = entryId,
                    oldContentKey = oldContentKey,
                    oldResourceKey = oldResourceKey,
                )
                syncChildCompletion(moved)
                return@await
            }
            val merged = existing.mergeWith(moved)
            upsertProgress(merged)
            entry_progress_stateQueries.deleteByKey(entryId, oldContentKey, oldResourceKey)
            syncChildCompletion(merged)
        }
    }

    private suspend fun Database.mergeProgress(incoming: EntryProgressState): EntryProgressState {
        val current = entry_progress_stateQueries.getByKey(
            entryId = incoming.entryId,
            contentKey = incoming.contentKey,
            resourceKey = incoming.resourceKey,
            mapper = EntryProgressStateMapper::mapState,
        ).awaitAsOneOrNull()
        val merged = current?.mergeWith(incoming) ?: incoming
        upsertProgress(merged)
        return merged
    }

    private suspend fun Database.upsertProgress(state: EntryProgressState) {
        entry_progress_stateQueries.upsert(
            entryId = state.entryId,
            chapterId = state.chapterId,
            contentKey = state.contentKey,
            resourceKey = state.resourceKey,
            resourceRevision = state.resourceRevision,
            locatorKind = state.locator.kind,
            position = state.locator.position,
            extent = state.locator.extent,
            progression = state.locator.progression,
            totalProgression = state.locator.totalProgression,
            extensions = state.locator.extensions.toString(),
            completed = state.completed,
            locatorUpdatedAt = state.locatorUpdatedAt,
            completionUpdatedAt = state.completionUpdatedAt,
        )
    }

    private suspend fun Database.syncChildCompletion(state: EntryProgressState) {
        val chapterId = state.chapterId ?: return
        val current = chaptersQueries.getChapterReadById(chapterId).awaitAsOneOrNull() ?: return
        if (current == state.completed) return
        chaptersQueries.update(
            entryId = null,
            url = null,
            name = null,
            scanlator = null,
            read = state.completed,
            bookmark = null,
            chapterNumber = null,
            sourceOrder = null,
            dateFetch = null,
            dateUpload = null,
            memo = null,
            chapterId = chapterId,
        )
    }
}
