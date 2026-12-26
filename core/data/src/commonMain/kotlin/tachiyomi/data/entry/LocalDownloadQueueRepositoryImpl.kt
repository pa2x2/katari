package tachiyomi.data.entry

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.data.DatabaseHandler
import tachiyomi.domain.entry.model.QueuedLocalDownload
import tachiyomi.domain.entry.repository.LocalDownloadQueueRepository

@Inject
@SingleIn(AppScope::class)
class LocalDownloadQueueRepositoryImpl(
    private val handler: DatabaseHandler,
) : LocalDownloadQueueRepository {

    override suspend fun getAll(): List<QueuedLocalDownload> =
        handler.awaitList { local_download_queueQueries.getAll(::QueuedLocalDownload) }

    override suspend fun replace(chapterIds: List<Long>) {
        handler.await(inTransaction = true) {
            local_download_queueQueries.clear()
            chapterIds.forEachIndexed { index, chapterId ->
                local_download_queueQueries.add(position = index.toLong(), chapterId = chapterId)
            }
        }
    }

    override suspend fun delete(chapterIds: Collection<Long>) {
        if (chapterIds.isEmpty()) return
        handler.await { local_download_queueQueries.delete(chapterIds) }
    }
}
