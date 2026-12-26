package tachiyomi.domain.entry.repository

import tachiyomi.domain.entry.model.QueuedLocalDownload

/** The chapters of local titles, of every profile, that wait to be downloaded from the sync server, in order. */
interface LocalDownloadQueueRepository {

    suspend fun getAll(): List<QueuedLocalDownload>

    suspend fun replace(chapterIds: List<Long>)

    suspend fun delete(chapterIds: Collection<Long>)
}
