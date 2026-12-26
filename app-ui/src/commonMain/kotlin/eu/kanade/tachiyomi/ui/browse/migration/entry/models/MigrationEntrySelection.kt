package eu.kanade.tachiyomi.ui.browse.migration.entry.models

import androidx.compose.runtime.Immutable
import tachiyomi.domain.entry.model.Entry

@Immutable
data class MigrationEntrySelectionGroup(
    val visibleEntry: Entry,
    val members: List<MigrationEntrySelectionMember>,
    val totalMemberCount: Int = members.size,
) {
    val key: Long
        get() = visibleEntry.id

    val rootEntryId: Long
        get() = visibleEntry.id

    val isMerged: Boolean
        get() = totalMemberCount > 1

    val eligibleMembers: List<MigrationEntrySelectionMember>
        get() = members.filter { it.availability == MigrationEntrySelectionAvailability.ELIGIBLE }

    /** The members that can move: those selected on their own and those the merged entry brings along. */
    val movingMembers: List<MigrationEntrySelectionMember>
        get() = members.filter {
            it.availability == MigrationEntrySelectionAvailability.ELIGIBLE ||
                it.availability == MigrationEntrySelectionAvailability.MOVES_ALONG
        }

    val eligibleEntryIds: Set<Long>
        get() = eligibleMembers.mapTo(linkedSetOf()) { it.entry.id }
}

@Immutable
data class MigrationEntrySelectionMember(
    val entry: Entry,
    val sourceName: String,
    val availability: MigrationEntrySelectionAvailability,
    val progress: MigrationEntrySelectionProgress = MigrationEntrySelectionProgress(),
)

enum class MigrationEntrySelectionAvailability {
    ELIGIBLE,

    /** Supplied by the merged entry's source, so it moves when the merged entry does and can't be selected. */
    MOVES_ALONG,
    OTHER_SOURCE,
    UNAVAILABLE,
}

@Immutable
data class MigrationEntrySelectionProgress(
    val consumedCount: Int = 0,
    val totalCount: Int = 0,
)
