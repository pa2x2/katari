package app.katari.entry.interactions.library

import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapterProgressSummary

/** Genuine media-specific progress evidence used by the shared Library Progress feature. */
interface EntryLibraryProgressProvider {
    /**
     * [progress] is [entry]'s own; a state in it is progress in one of [entry]'s chapters, which the database's foreign
     * key guarantees.
     */
    fun evidence(entry: Entry, progress: EntryChapterProgressSummary): EntryLibraryProgressEvidence
}

data class EntryLibraryProgressEvidence(
    val hasMediaProgress: Boolean,
    val inProgressItemId: Long?,
    val inProgressFraction: Float?,
    val lastActivityAt: Long,
)
