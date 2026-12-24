package tachiyomi.data.entry

import app.cash.sqldelight.async.coroutines.awaitAsOne
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.data.DatabaseHandler
import tachiyomi.domain.entry.model.QueuedChapterWork
import tachiyomi.domain.entry.repository.EntryChapterWorkQueueRepository

@OptIn(ExperimentalCoroutinesApi::class)
@Inject
@SingleIn(AppScope::class)
class EntryChapterWorkQueueRepositoryImpl(
    private val handler: DatabaseHandler,
    private val profileProvider: ActiveProfileProvider,
) : EntryChapterWorkQueueRepository {

    override suspend fun getAll(): List<QueuedChapterWork> {
        return handler.awaitList {
            entry_chapter_work_queueQueries.getByProfile(profileProvider.activeProfileId, ::mapItem)
        }
    }

    override fun subscribeAll(): Flow<List<QueuedChapterWork>> {
        return profileProvider.activeProfileIdFlow.flatMapLatest { profileId ->
            handler.subscribeToList { entry_chapter_work_queueQueries.getByProfile(profileId, ::mapItem) }
        }
    }

    override suspend fun getByChapters(chapterIds: Collection<Long>): List<QueuedChapterWork> {
        if (chapterIds.isEmpty()) return emptyList()
        return handler.awaitList { entry_chapter_work_queueQueries.getByChapters(chapterIds, ::mapItem) }
    }

    override fun subscribeWaitingForDownload(): Flow<List<QueuedChapterWork>> {
        return handler.subscribeToList { entry_chapter_work_queueQueries.getWaitingForDownload(::mapItem) }
    }

    override fun subscribeFailed(): Flow<List<QueuedChapterWork>> {
        return handler.subscribeToList { entry_chapter_work_queueQueries.getFailed(::mapItem) }
    }

    override suspend fun enqueue(
        kind: String,
        entryId: Long,
        chapterIds: List<Long>,
        state: QueuedChapterWork.State,
        setup: String?,
        first: Boolean,
        queuedAt: Long,
        failure: String?,
    ) {
        handler.await(inTransaction = true) {
            val range = entry_chapter_work_queueQueries.getPositionRange(profileProvider.activeProfileId)
                .awaitAsOne()
            val start = if (first) (range.first ?: 0L) - chapterIds.size else (range.last ?: -1L) + 1
            chapterIds.forEachIndexed { index, chapterId ->
                entry_chapter_work_queueQueries.upsert(
                    kind = kind,
                    chapterId = chapterId,
                    entryId = entryId,
                    position = start + index,
                    state = state.toDb(),
                    failure = failure,
                    setup = setup,
                    queuedAt = queuedAt,
                )
            }
        }
    }

    override suspend fun setState(
        kind: String,
        chapterId: Long,
        state: QueuedChapterWork.State,
        failure: String?,
    ) {
        handler.await { entry_chapter_work_queueQueries.setState(state.toDb(), failure, kind, chapterId) }
    }

    override suspend fun moveToFront(kind: String, chapterIds: List<Long>) {
        handler.await(inTransaction = true) {
            val first = entry_chapter_work_queueQueries.getPositionRange(profileProvider.activeProfileId)
                .awaitAsOne()
                .first ?: 0L
            chapterIds.forEachIndexed { index, chapterId ->
                entry_chapter_work_queueQueries.setPosition(first - chapterIds.size + index, kind, chapterId)
            }
        }
    }

    override suspend fun delete(kind: String, chapterIds: Collection<Long>) {
        if (chapterIds.isEmpty()) return
        handler.await { entry_chapter_work_queueQueries.delete(kind, chapterIds) }
    }

    private fun mapItem(
        kind: String,
        chapterId: Long,
        entryId: Long,
        position: Long,
        state: String,
        failure: String?,
        setup: String?,
        queuedAt: Long,
        profileId: Long,
    ) = QueuedChapterWork(
        kind = kind,
        chapterId = chapterId,
        entryId = entryId,
        profileId = profileId,
        position = position,
        state = when (state) {
            WAITING_FOR_DOWNLOAD -> QueuedChapterWork.State.WaitingForDownload
            QUEUED -> QueuedChapterWork.State.Queued
            else -> QueuedChapterWork.State.Failed
        },
        failure = failure,
        setup = setup,
        queuedAt = queuedAt,
    )

    private fun QueuedChapterWork.State.toDb() = when (this) {
        QueuedChapterWork.State.WaitingForDownload -> WAITING_FOR_DOWNLOAD
        QueuedChapterWork.State.Queued -> QUEUED
        QueuedChapterWork.State.Failed -> FAILED
    }

    private companion object {
        const val WAITING_FOR_DOWNLOAD = "waiting_for_download"
        const val QUEUED = "queued"
        const val FAILED = "failed"
    }
}
