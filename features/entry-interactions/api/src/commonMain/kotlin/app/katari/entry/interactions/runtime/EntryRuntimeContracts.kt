package app.katari.entry.interactions.runtime

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.EntryChapter
import java.io.File

/** The reader's chapter page cache, the same store on every platform, which downloads take already-read pages from. */
interface EntryPageImageCache {
    /** Measured on disk, so read it off the main thread. */
    val sizeBytes: Long
    fun isImageInCache(imageUrl: String): Boolean
    fun getImageFile(imageUrl: String): File
    fun clear(): Int
}

/** What a video engine keeps on disk of the media it streamed. An engine that only reads ahead in memory has none. */
interface EntryPlayerCache {
    /** Measured on disk, so read it off the main thread. */
    val sizeBytes: Long
    fun clear(): Int
}

interface EntryScanlatorFilterDataSource {
    fun childrenChanged(entryIds: Collection<Long>): Flow<Unit>
    suspend fun children(entryIds: Collection<Long>): List<EntryChapter>
    fun excludedScanlatorsChanged(profileId: Long?, entryIds: Collection<Long>): Flow<Unit>
    suspend fun excludedScanlators(profileId: Long?, entryIds: Collection<Long>): Map<Long, Set<String>>
    suspend fun setExcludedScanlators(profileId: Long?, entryIds: Collection<Long>, excluded: Set<String>)
}
