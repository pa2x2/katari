package tachiyomi.domain.library.update.model

/**
 * What one library update did once it ended. Unlike a [LibraryUpdateRunSummary], which also counts what later updates
 * of part of the library decided, it holds only the update's own decisions, whatever part of the library it covered.
 *
 * @param updateId the update's id from [LibraryUpdateStart].
 * @param titleErrors why the only title the update covered couldn't be checked, one for each different reason its
 * sources gave; null among them stands for no reason. Empty when the update covered more or checked some of it.
 * @param skippedEntryIds what its skip rules left out, for checking them after all.
 */
data class LibraryUpdateResult(
    val updateId: String,
    val counts: LibraryUpdateOutcomeCounts,
    val titleErrors: Set<String?>,
    val skippedEntryIds: List<Long>,
) {
    companion object {
        /** @param titles how many library titles the update covered, a merged one counting once. */
        fun of(updateId: String, titles: Int, statuses: List<EntryUpdateStatus>) = LibraryUpdateResult(
            updateId = updateId,
            counts = LibraryUpdateOutcomeCounts.of(statuses),
            titleErrors = if (titles == 1 && statuses.all { it.outcome == EntryUpdateOutcome.FAILED }) {
                statuses.mapTo(mutableSetOf(), EntryUpdateStatus::error)
            } else {
                emptySet()
            },
            skippedEntryIds = statuses.filter { it.outcome == EntryUpdateOutcome.SKIPPED }.map { it.entryId },
        )
    }
}
