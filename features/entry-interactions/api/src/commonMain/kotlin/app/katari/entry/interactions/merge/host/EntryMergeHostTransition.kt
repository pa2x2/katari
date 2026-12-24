package app.katari.entry.interactions.merge.host

import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.Entry

/** One feature-owned database transition. It is deliberately not a general-purpose membership mutation API. */
sealed interface EntryMergeHostTransition {
    val operationId: String
    val profileId: Long

    data class CommitEditor(
        override val operationId: String,
        override val profileId: Long,
        val expected: EntryMergeHostExpectation,
        val preparations: List<EntryMergeHostPreparation>,
        val target: EntryMergeHostMemberKey,
        /** The title a merge made anew takes its name, notes and settings from; an existing merge keeps its own. */
        val owner: EntryMergeHostMemberKey,
        val orderedEntries: List<EntryMergeHostMemberKey>,
        val removedEntries: Set<EntryMergeHostMemberKey>,
        val libraryRemovalEntries: Set<EntryMergeHostMemberKey>,
        val consequenceRequests: List<EntryMergeConsequenceRequest>,
    ) : EntryMergeHostTransition

    data class ChangeExistingGroup(
        override val operationId: String,
        override val profileId: Long,
        val expected: EntryMergeMembershipSnapshot,
        val replacementTargetEntryId: Long?,
        val replacementOrderedEntryIds: List<Long>,
        val visibleEntryId: Long?,
        val libraryRemovalEntryIds: Set<Long>,
        val consequenceRequests: List<EntryMergeConsequenceRequest>,
    ) : EntryMergeHostTransition

    data class ReplaceForMigration(
        override val operationId: String,
        override val profileId: Long,
        val expectedGroups: List<EntryMergeMembershipSnapshot>,
        val currentEntryId: Long,
        val replacementEntryId: Long,
        val replacementGroups: List<EntryMergeMembershipSnapshot>,
        /** Members of [expectedGroups] that leave the Library with the replaced entry. */
        val libraryRemovalEntryIds: Set<Long>,
    ) : EntryMergeHostTransition

    /**
     * Applies a merged entry's source listing: replaces [rootEntryId]'s listing and the members it no longer lists,
     * replaces [expectedGroups] with [groups], and moves entries in or out of the Library with their merged entry.
     */
    data class SyncSourceGroup(
        override val operationId: String,
        override val profileId: Long,
        val rootEntryId: Long,
        val expectedListing: List<Long>,
        val listing: List<Long>,
        val expectedGroups: List<EntryMergeMembershipSnapshot>,
        val groups: List<EntryMergeMembershipSnapshot>,
        val libraryAdditionEntryIds: Set<Long>,
        val libraryAdditionCategoryIds: List<Long>,
        val libraryRemovalEntryIds: Set<Long>,
        /** Members of the root's merge the source listed before and lists no longer, none of them in [listing]. */
        val unlisted: Set<Long>,
        /** Download folder names for listed members that have none yet; a member's name never changes once stored. */
        val downloadTitles: Map<Long, String> = emptyMap(),
        /** The names the source listed members under, which become their titles; a member's details can't rename it. */
        val titles: Map<Long, String> = emptyMap(),
    ) : EntryMergeHostTransition

    data class RestoreBackupGroup(
        override val operationId: String,
        override val profileId: Long,
        val expectedGroups: List<EntryMergeMembershipSnapshot>,
        val targetEntryId: Long,
        val orderedEntryIds: List<Long>,
        /** [EntryMergeMembershipSnapshot.swappedEntryId], as it was when the backup was made. */
        val swappedEntryId: Long?,
    ) : EntryMergeHostTransition
}

data class EntryMergeHostExpectation(
    val type: EntryType,
    val entries: List<EntryMergeHostExpectedEntry>,
)

data class EntryMergeHostExpectedEntry(
    val key: EntryMergeHostMemberKey,
    val entry: Entry,
    val persistedEntryId: Long?,
    val membership: EntryMergeMembershipSnapshot?,
)

@JvmInline
value class EntryMergeHostMemberKey(val value: String) {
    init {
        require(value.isNotBlank()) { "Merge host member key cannot be blank" }
    }
}

data class EntryMergeHostPreparation(
    val key: EntryMergeHostMemberKey,
    val entry: Entry,
    val categoryIds: List<Long>,
)

data class EntryMergeConsequenceRequest(
    val memberKey: EntryMergeHostMemberKey?,
    val entryId: Long?,
    val participantId: String,
    val schemaVersion: Int,
    val payload: String = "",
) {
    init {
        require((memberKey == null) != (entryId == null)) {
            "A Merge consequence must identify either an editor member or a persisted Entry"
        }
        require(participantId.isNotBlank()) { "Merge consequence participant ID cannot be blank" }
        require(schemaVersion > 0) { "Merge consequence schema version must be positive" }
    }
}

sealed interface EntryMergeHostTransitionResult {
    data class Applied(
        val visibleEntryId: Long?,
    ) : EntryMergeHostTransitionResult

    data object Conflict : EntryMergeHostTransitionResult

    data class OperationalFailure(
        val retryable: Boolean,
    ) : EntryMergeHostTransitionResult
}
