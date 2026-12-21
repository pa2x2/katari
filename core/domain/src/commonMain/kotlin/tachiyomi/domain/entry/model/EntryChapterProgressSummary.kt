package tachiyomi.domain.entry.model

/**
 * An entry's progress in its chapters as a list of many entries reads it: the progress in chapters not finished yet in
 * full, and all of it, finished or not, as totals per locator kind. Progress naming no chapter is left out.
 */
data class EntryChapterProgressSummary(
    val unfinished: List<EntryProgressState>,
    val totals: List<EntryProgressKindTotals>,
) {
    companion object {
        val None = EntryChapterProgressSummary(emptyList(), emptyList())
    }
}

/** Totals over an entry's chapter progress whose locators are of [locatorKind]. */
data class EntryProgressKindTotals(
    val locatorKind: String,
    /** Null when no locator has a position. */
    val maxPosition: Long?,
    /** Whether any locator isn't [EntryProgressLocator.isEmpty]. */
    val anyLocator: Boolean,
    val lastLocatorUpdatedAt: Long,
    val lastCompletionUpdatedAt: Long,
)
