package tachiyomi.domain.library.update.model

/** What a library update did, in numbers. */
data class LibraryUpdateOutcomeCounts(
    val checked: Int,
    val newChapters: Int,
    val failed: Int,
    val skipped: Int,
    /** Entries the update left out because they are set to never be checked. */
    val neverChecked: Int,
    /** Entries the update left out because their category, source or type is switched off. */
    val switchedOff: Int,
) {
    companion object {
        fun of(statuses: List<EntryUpdateStatus>) = LibraryUpdateOutcomeCounts(
            checked = statuses.count { it.outcome in CHECKED_OUTCOMES },
            newChapters = statuses.newChapterCount(),
            failed = statuses.failedCount(),
            skipped = statuses.count { it.outcome == EntryUpdateOutcome.SKIPPED },
            neverChecked = statuses.count { it.reason == EntryUpdateDecisionReason.ENTRY_NEVER },
            switchedOff = statuses.count { it.reason in SWITCH_REASONS },
        )

        private val CHECKED_OUTCOMES = setOf(
            EntryUpdateOutcome.NEW_CHAPTERS,
            EntryUpdateOutcome.NO_CHANGES,
            EntryUpdateOutcome.FAILED,
        )
        private val SWITCH_REASONS = setOf(
            EntryUpdateDecisionReason.CATEGORY_OFF,
            EntryUpdateDecisionReason.SOURCE_OFF,
            EntryUpdateDecisionReason.TYPE_OFF,
        )
    }
}
