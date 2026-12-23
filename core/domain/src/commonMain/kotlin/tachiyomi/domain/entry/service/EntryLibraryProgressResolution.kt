package tachiyomi.domain.entry.service

import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapterCounts

/**
 * Domain-side port used while constructing unified Library items.
 *
 * The application-facing implementation is owned by the Entry Library Progress feature. Keeping this neutral port in
 * Domain avoids reversing the existing `entry-interactions:api -> domain` dependency.
 */
interface EntryLibraryProgressResolutionPort {
    /** Every member's resolution, by entry ID. */
    suspend fun calculateBatch(
        members: List<EntryLibraryProgressMember>,
    ): Map<Long, EntryLibraryProgressResolution>

    /** [versions] is the progress of a merge of versions, which counts a chapter once for all its copies; else null. */
    fun merge(
        entryType: EntryType,
        members: List<EntryLibraryProgressSummary>,
        versions: EntryChapterProgress?,
    ): EntryLibraryProgressResolution
}

data class EntryLibraryProgressMember(
    val entry: Entry,
    val chapterCounts: EntryChapterCounts,
    val lastRead: Long,
)

sealed interface EntryLibraryProgressResolution {
    data class Available(val summary: EntryLibraryProgressSummary) : EntryLibraryProgressResolution
    data class Inapplicable(val type: EntryType) : EntryLibraryProgressResolution
}

data class EntryLibraryProgressSummary(
    val totalCount: Long,
    val consumedCount: Long,
    val hasStarted: Boolean,
    val bookmarkCount: Long?,
    val inProgressItemId: Long?,
    val inProgressFraction: Float?,
    val lastRead: Long,
    val continueTarget: EntryLibraryContinueTarget,
) {
    val unconsumedCount: Long
        get() = totalCount - consumedCount
}

sealed interface EntryLibraryContinueTarget {
    data object Inapplicable : EntryLibraryContinueTarget
    data object NoNext : EntryLibraryContinueTarget
    data object Available : EntryLibraryContinueTarget
}
