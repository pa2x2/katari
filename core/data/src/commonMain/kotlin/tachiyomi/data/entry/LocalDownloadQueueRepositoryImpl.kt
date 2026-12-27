package tachiyomi.data.entry

import app.katari.localtitle.LocalTitleKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import tachiyomi.data.DatabaseHandler
import tachiyomi.domain.entry.model.QueuedLocalDownload
import tachiyomi.domain.entry.repository.LocalDownloadQueueRepository
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID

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

    override suspend fun getChaptersOf(title: LocalTitleKey): List<QueuedLocalDownload> =
        handler.awaitList {
            local_download_queueQueries.chaptersOf(
                LOCAL_SOURCE_ID,
                title.folder,
                title.type.name.lowercase(),
                ::QueuedLocalDownload,
            )
        }

    override fun subscribeNewestChapters(): Flow<Map<LocalTitleKey, Long>> =
        handler.subscribeToList { local_download_queueQueries.newestChapters(LOCAL_SOURCE_ID) }
            .map { rows ->
                rows.associate {
                    LocalTitleKey(EntryType.valueOf(it.type.uppercase()), it.folder) to
                        checkNotNull(it.chapter_id)
                }
            }
            .distinctUntilChanged()
}
