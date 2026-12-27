package tachiyomi.domain.entry.repository

import app.katari.localtitle.LocalTitleKey
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.QueuedLocalDownload

/** The chapters of local titles, of every profile, that wait to be downloaded from the sync server, in order. */
interface LocalDownloadQueueRepository {

    suspend fun getAll(): List<QueuedLocalDownload>

    suspend fun replace(chapterIds: List<Long>)

    suspend fun delete(chapterIds: Collection<Long>)

    /**
     * The chapters of [title] in the order they are read, those of an entry in a library first: each profile that has
     * the title has them all.
     */
    suspend fun getChaptersOf(title: LocalTitleKey): List<QueuedLocalDownload>

    /**
     * The id of the chapter each local title got last, whichever profile's entry of it is meant; emitted again as one
     * gets another.
     */
    fun subscribeNewestChapters(): Flow<Map<LocalTitleKey, Long>>
}
