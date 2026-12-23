package tachiyomi.domain.entry.repository

import eu.kanade.tachiyomi.source.entry.EntryReadingMode
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.EntryUpdateStrategy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import tachiyomi.domain.entry.model.Entry

interface EntryRepository {

    suspend fun getEntryById(id: Long): Entry?

    suspend fun getEntryById(id: Long, profileId: Long): Entry?

    /**
     * The merged entry whose source lists [entryId] as one of its titles, such as the show listing its season, which
     * then names the title for its place there ("Season 1"); null when no source lists it.
     */
    suspend fun getSourceMergeRoot(entryId: Long, profileId: Long): Entry?

    suspend fun getEntriesByIds(entryIds: List<Long>): List<Entry> {
        return entryIds.distinct().sorted().mapNotNull { getEntryById(it) }
    }

    suspend fun getEntriesByIds(entryIds: List<Long>, profileId: Long): List<Entry> {
        return entryIds.distinct().sorted().mapNotNull { getEntryById(it, profileId) }
    }

    fun getEntryByIdAsFlow(id: Long): Flow<Entry>

    /**
     * The reading mode the source of the series [seriesId] suggests: its own, or for a merge's main title the first of
     * its other titles' in the merge's order; null when none suggests one.
     */
    fun observeSuggestedReadingMode(seriesId: Long): Flow<EntryReadingMode?>

    fun getEntriesByIdsAsFlow(entryIds: List<Long>): Flow<List<Entry>> {
        val entryFlows = entryIds.distinct().sorted().map { getEntryByIdAsFlow(it) }
        return if (entryFlows.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(entryFlows) { it.toList() }
        }
    }

    suspend fun getEntryByUrlAndSourceId(
        url: String,
        sourceId: Long,
        type: EntryType,
    ): Entry?

    suspend fun getEntryByUrlAndSourceId(
        url: String,
        sourceId: Long,
        type: EntryType,
        profileId: Long,
    ): Entry?

    fun getEntryByUrlAndSourceIdAsFlow(
        url: String,
        sourceId: Long,
        type: EntryType,
    ): Flow<Entry?>

    fun getEntryByUrlAndSourceIdAsFlow(
        url: String,
        sourceId: Long,
        type: EntryType,
        profileId: Long,
    ): Flow<Entry?>

    suspend fun getFavorites(): List<Entry>

    suspend fun getFavoritesByProfile(profileId: Long): List<Entry>

    suspend fun getAllEntriesByProfile(profileId: Long): List<Entry>

    suspend fun getReadEntriesNotInLibrary(): List<Entry>

    suspend fun getReadEntriesNotInLibraryByProfile(profileId: Long): List<Entry>

    suspend fun getNonLibraryEntriesBySources(
        sourceIds: List<Long>,
        keepReadEntries: Boolean,
    ): List<Entry>

    /**
     * The other titles, of any profile and in the library or not, whose downloads are the same files as [entry]'s.
     * [entry] itself may be deleted already.
     */
    suspend fun getEntriesSharingDownloads(entry: Entry): List<Entry>

    suspend fun getLibraryEntries(): List<Entry>

    fun getLibraryEntriesAsFlow(): Flow<List<Entry>>

    fun getLibraryEntriesAsFlow(profileId: Long): Flow<List<Entry>>

    suspend fun getLibraryLastRead(): Map<Long, Long> = emptyMap()

    suspend fun getLibraryLastRead(profileId: Long): Map<Long, Long> = emptyMap()

    fun getFavoritesBySourceId(sourceId: Long): Flow<List<Entry>>

    suspend fun getUpcomingEntries(
        profileId: Long,
        statuses: Set<Int>,
        types: Set<EntryType>,
        excludedCategories: List<Long>,
        includedCategories: List<Long>,
    ): Flow<List<Entry>>

    suspend fun resetViewerFlags(): Boolean

    suspend fun setCategories(entryId: Long, categoryIds: List<Long>)

    suspend fun updateDisplayName(entryId: Long, displayName: String?): Boolean

    suspend fun updateNotes(entryId: Long, profileId: Long, notes: String): Boolean {
        val entry = getEntryById(entryId, profileId) ?: return false
        return update(entry.copy(notes = notes), profileId)
    }

    suspend fun insert(entry: Entry): Long

    suspend fun insert(entry: Entry, profileId: Long): Long

    suspend fun insertOrUpdate(entry: Entry): Entry

    suspend fun insertOrUpdate(entry: Entry, profileId: Long): Entry

    suspend fun insertOrUpdateBatch(entries: List<Entry>): List<Entry> {
        return entries.map { insertOrUpdate(it) }
    }

    suspend fun insertOrUpdateBatch(entries: List<Entry>, profileId: Long): List<Entry> {
        return entries.map { insertOrUpdate(it, profileId) }
    }

    suspend fun update(entry: Entry): Boolean

    suspend fun update(entry: Entry, profileId: Long): Boolean

    suspend fun updateFromSource(entry: Entry): Boolean

    suspend fun setViewerFlags(id: Long, viewerFlags: Long): Boolean

    suspend fun setChapterFlags(id: Long, flags: Long): Boolean

    suspend fun setUpdateStrategy(id: Long, strategy: EntryUpdateStrategy): Boolean

    suspend fun setLibraryPinned(profileId: Long, entryIds: List<Long>, libraryPinned: Boolean) {
        entryIds.distinct().forEach { entryId ->
            val entry = getEntryById(entryId, profileId) ?: return@forEach
            if (entry.favorite && entry.libraryPinned != libraryPinned) {
                val _ = update(entry.copy(libraryPinned = libraryPinned), profileId)
            }
        }
    }

    suspend fun getCoverHash(entryId: Long, coverLastModified: Long): Long?

    suspend fun upsertCoverHash(entryId: Long, coverLastModified: Long, hash: Long)
}
