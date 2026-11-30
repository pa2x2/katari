package app.katari.entry.interactions.merge

sealed interface EntryMergePreparationResult {
    data class Ready(
        val editor: EntryMergeEditorProjection,
    ) : EntryMergePreparationResult

    data class Rejected(
        val reason: EntryMergeRejection,
        /**
         * The selected entries [reason] is about: those of a type other than most of the selection, those already in a
         * merge, or those whose source lists them as a merged entry. Empty when it isn't about some of them.
         */
        val entryIds: Set<Long> = emptySet(),
    ) : EntryMergePreparationResult
}

sealed interface EntryMergeExecutionResult {
    data class Applied(
        val outcome: EntryMergeWorkflowOutcome,
    ) : EntryMergeExecutionResult

    data class Rejected(
        val reason: EntryMergeRejection,
    ) : EntryMergeExecutionResult

    /** The Merge-feature-issued edit reference no longer describes authoritative state. */
    data object Conflict : EntryMergeExecutionResult

    data class OperationalFailure(
        val retryable: Boolean,
    ) : EntryMergeExecutionResult
}

/** Optional navigation target produced by the completed workflow; it exposes no group or member list. */
data class EntryMergeWorkflowOutcome(
    val visibleSubject: EntryMergeSubject?,
    val followUp: EntryMergeFollowUp,
)

enum class EntryMergeFollowUp {
    COMPLETE,
    PENDING,
}

enum class EntryMergeRejection {
    EMPTY_SELECTION,
    TOO_FEW_ENTRIES,
    DUPLICATE_ENTRIES,
    MIXED_ENTRY_TYPES,
    MIXED_PROFILES,
    MULTIPLE_EXISTING_GROUPS,
    UNRECOGNIZED_EDIT_REFERENCE,
    ENTRY_NOT_IN_EDITOR,
    TARGET_REMOVED,
    INVALID_ORDER,
    PREPARATION_MISSING,

    /** The selection holds two entries merged by their source; a merge holds at most one. */
    MULTIPLE_SOURCE_GROUPS,

    /** The edit would remove, move or replace what a merged entry's source supplies. */
    LOCKED_MEMBER,
}
