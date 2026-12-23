package tachiyomi.domain.library.update.model

/**
 * What one library update did once it ended. Unlike a [LibraryUpdateRunSummary], which also counts what later updates
 * of part of the library decided, it holds only the update's own decisions, whatever part of the library it covered.
 *
 * @param updateId the update's id from [LibraryUpdateStart].
 * @param skippedEntryIds what its skip rules left out, for checking them after all.
 */
data class LibraryUpdateResult(
    val updateId: String,
    val counts: LibraryUpdateOutcomeCounts,
    val skippedEntryIds: List<Long>,
) {
    companion object {
        fun of(updateId: String, statuses: List<EntryUpdateStatus>) = LibraryUpdateResult(
            updateId = updateId,
            counts = LibraryUpdateOutcomeCounts.of(statuses),
            skippedEntryIds = statuses.filter { it.outcome == EntryUpdateOutcome.SKIPPED }.map { it.entryId },
        )
    }
}
