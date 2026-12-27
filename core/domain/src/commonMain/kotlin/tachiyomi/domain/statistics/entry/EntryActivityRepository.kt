package tachiyomi.domain.statistics.entry

import kotlinx.coroutines.flow.Flow

interface EntryActivityRepository {
    fun subscribeSummary(entryIds: List<Long>): Flow<EntryActivitySummary>

    fun subscribeChapterDurations(entryIds: List<Long>): Flow<List<EntryChapterDuration>>
}
