package app.katari.entry.interactions.library

import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryProgressState

/** Genuine media-specific progress evidence used by the shared Library Progress feature. */
interface EntryLibraryProgressProvider {
    /**
     * [progressStates] are all of [entry]'s own; one with a chapter ID is progress in one of [entry]'s chapters, which
     * the database's foreign key guarantees.
     */
    fun evidence(entry: Entry, progressStates: List<EntryProgressState>): EntryLibraryProgressEvidence
}

data class EntryLibraryProgressEvidence(
    val hasMediaProgress: Boolean,
    val inProgressItemId: Long?,
    val inProgressFraction: Float?,
    val lastActivityAt: Long,
)
