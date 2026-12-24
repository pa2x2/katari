package app.katari.entry.interactions.merge

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.Entry

/**
 * Purpose-specific visible-Entry resolution for navigation and notification destinations, and for the title a series'
 * viewer settings are kept for.
 */
interface EntryMergeNavigationFeature {
    suspend fun resolveNavigation(subject: EntryMergeSubject): EntryMergeNavigationProjection

    fun observeNavigation(subject: EntryMergeSubject): Flow<EntryMergeNavigationProjection>

    /**
     * What [entry] is called on its own, where a merged entry names its titles. A main title that took over from
     * another shows the merged entry's name instead, and the other one the main title's, until they are split.
     */
    suspend fun ownTitle(entry: Entry): String
}

data class EntryMergeNavigationProjection(
    val requestedSubject: EntryMergeSubject,
    val visibleEntryId: Long,
)
