package app.katari.entry.interactions.library

import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.core.common.preference.TriState

/** Feature-owned boundary for Library filter availability, policy, and matching. */
interface EntryLibraryFilterFeature {
    fun filter(request: EntryLibraryFilterRequest): EntryLibraryFilterResult
}

data class EntryLibraryFilterRequest(
    val targets: List<EntryLibraryFilterTarget>,
    val policy: EntryLibraryFilterPolicy,
)

data class EntryLibraryFilterTarget(
    val type: EntryType,
    val isDownloadedOrLocal: Boolean,
    val hasUnconsumed: Boolean?,
    val hasStarted: Boolean?,
    val hasBookmarks: Boolean?,
    val isCompleted: Boolean,
    val isOutsideReleasePeriod: Boolean,
    val hasOwnNewChapterChoice: Boolean,
)

data class EntryLibraryFilterPolicy(
    val downloadedOnly: Boolean,
    val downloaded: TriState,
    val unconsumed: TriState,
    val notStarted: TriState,
    val bookmarked: TriState,
    val completed: TriState,
    val outsideReleasePeriod: TriState,
    val outsideReleasePeriodEnabled: Boolean,
    val ownNewChapterChoice: TriState,
)

enum class EntryLibraryFilterKind {
    DOWNLOADED,
    UNCONSUMED,
    NOT_STARTED,
    BOOKMARKED,
    COMPLETED,
    OUTSIDE_RELEASE_PERIOD,
    OWN_NEW_CHAPTER_CHOICE,
}

/** @param activeFilters the filters that narrowed the targets, in the filter page's order. */
data class EntryLibraryFilterResult(
    val includedTargetIndices: List<Int>,
    val activeFilters: Map<EntryLibraryFilterKind, TriState>,
    val availability: EntryLibraryFilterAvailability,
)

data class EntryLibraryFilterAvailability(
    val progressSummary: EntryLibraryFilterControlAvailability,
    val bookmarking: EntryLibraryFilterControlAvailability,
    val outsideReleasePeriod: EntryLibraryFilterControlAvailability,
)

data class EntryLibraryFilterControlAvailability(
    val applicableTypes: Set<EntryType>,
    val inapplicableTypes: Set<EntryType>,
) {
    val isAvailable: Boolean
        get() = applicableTypes.isNotEmpty()
}
