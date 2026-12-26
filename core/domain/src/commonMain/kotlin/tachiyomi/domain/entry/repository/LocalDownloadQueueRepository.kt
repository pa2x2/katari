package tachiyomi.domain.entry.repository

import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.QueuedLocalDownload

/** The chapters of local titles, of every profile, that wait to be downloaded from the sync server, in order. */
interface LocalDownloadQueueRepository {

    suspend fun getAll(): List<QueuedLocalDownload>

    suspend fun replace(chapterIds: List<Long>)

    suspend fun delete(chapterIds: Collection<Long>)

    /**
     * The chapters of the local title of [type] in [folder] in the order they are read, those of an entry in a library
     * first: each profile that has the title has them all.
     */
    suspend fun getChaptersOf(type: EntryType, folder: String): List<QueuedLocalDownload>

    /**
     * How many chapters each local title has, those of its entries in every profile together, by its type and folder;
     * emitted again as they change.
     */
    fun subscribeChapterCounts(): Flow<Map<Pair<EntryType, String>, Long>>
}
