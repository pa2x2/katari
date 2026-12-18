package app.katari.entry.interactions.merge

import kotlinx.coroutines.flow.Flow

/**
 * Purpose-specific visible-Entry resolution for navigation and notification destinations, and for the title a series'
 * viewer settings are kept for.
 */
interface EntryMergeNavigationFeature {
    suspend fun resolveNavigation(subject: EntryMergeSubject): EntryMergeNavigationProjection

    fun observeNavigation(subject: EntryMergeSubject): Flow<EntryMergeNavigationProjection>
}

data class EntryMergeNavigationProjection(
    val requestedSubject: EntryMergeSubject,
    val visibleEntryId: Long,
)
