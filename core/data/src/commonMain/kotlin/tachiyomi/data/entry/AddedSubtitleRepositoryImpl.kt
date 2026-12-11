package tachiyomi.data.entry

import app.cash.sqldelight.async.coroutines.awaitAsOne
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tachiyomi.data.DatabaseHandler
import tachiyomi.data.Episode_added_subtitles
import tachiyomi.domain.entry.model.AddedSubtitle
import tachiyomi.domain.entry.repository.AddedSubtitleRepository

@Inject
@SingleIn(AppScope::class)
class AddedSubtitleRepositoryImpl(
    private val handler: DatabaseHandler,
) : AddedSubtitleRepository {

    override fun subscribe(chapterId: Long): Flow<List<AddedSubtitle>> =
        handler.subscribeToList { episode_added_subtitlesQueries.getByChapterId(chapterId) }
            .map { rows -> rows.map { it.toAddedSubtitle() } }

    override suspend fun ids(): Set<Long> = handler.awaitList { episode_added_subtitlesQueries.ids() }.toSet()

    override suspend fun idOf(chapterId: Long, service: String, serviceFileId: String): Long? =
        handler.awaitOneOrNull { episode_added_subtitlesQueries.idOf(chapterId, service, serviceFileId) }

    override suspend fun add(subtitle: AddedSubtitle): Long = handler.await(inTransaction = true) {
        episode_added_subtitlesQueries.insert(
            chapterId = subtitle.chapterId,
            service = subtitle.service,
            serviceFileId = subtitle.serviceFileId,
            release = subtitle.release,
            language = subtitle.language,
            format = subtitle.format,
            addedAt = subtitle.addedAt,
        )
        episode_added_subtitlesQueries.idOf(subtitle.chapterId, subtitle.service, subtitle.serviceFileId)
            .awaitAsOne()
    }

    override suspend fun delete(id: Long) {
        handler.await { episode_added_subtitlesQueries.delete(id) }
    }

    private fun Episode_added_subtitles.toAddedSubtitle() = AddedSubtitle(
        id = _id,
        chapterId = chapter_id,
        service = service,
        serviceFileId = service_file_id,
        release = release,
        language = language,
        format = format,
        addedAt = added_at,
    )
}
