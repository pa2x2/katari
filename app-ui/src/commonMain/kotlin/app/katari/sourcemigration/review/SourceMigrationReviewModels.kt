package app.katari.sourcemigration.review

import app.katari.sourcemigration.session.model.SourceMigrationItemState
import app.katari.sourcemigration.session.model.SourceMigrationSession
import app.katari.sourcemigration.session.model.SourceMigrationSessionGroupMember
import app.katari.sourcemigration.session.model.SourceMigrationSessionItem
import tachiyomi.domain.entry.model.EntryCover
import java.io.Serializable

internal enum class SourceMigrationReviewFilter {
    ALL,
    READY,
    FOUND,
    SEARCHING,
    NEEDS_REVIEW,
    NO_MATCH,
    JOINED,
    NOT_MOVED,
}

/** The entry picked in the search by hand to replace [sourceEntryId]; Android saves it with the screen that holds it. */
internal data class ReceivedMatch(val sourceEntryId: Long, val targetEntryId: Long) : Serializable

/** The cover of an entry that isn't in the library, such as a replacement. */
internal fun coverOutsideLibrary(sourceId: Long, thumbnailUrl: String?) = EntryCover(
    entryId = -1L,
    sourceId = sourceId,
    isFavorite = false,
    url = thumbnailUrl,
    lastModified = 0L,
)

internal data class SourceMigrationReviewGroup(
    val id: Long,
    val visibleEntryId: Long,
    val title: String,
    val memberCount: Int,
    val mappings: List<SourceMigrationReviewMapping>,
    val notSelectedMembers: List<SourceMigrationReviewMember>,
) {
    val readyMappings: List<SourceMigrationReviewMapping>
        get() = mappings.filter { it.item.state == SourceMigrationItemState.READY }

    val allReadyMappingsIncluded: Boolean
        get() = readyMappings.isNotEmpty() && readyMappings.all { it.item.included }
}

internal data class SourceMigrationReviewMapping(
    val item: SourceMigrationSessionItem,
    val sourceTitle: String,
    val sourceCover: EntryCover,
    val sourceName: String,
    val targetSourceName: String?,
) {
    val targetCover: EntryCover?
        get() = item.targetSourceId?.let { coverOutsideLibrary(it, item.targetThumbnailUrl) }

    /** Whether an extension moved the entry onto a series already in the library. */
    val hasJoined: Boolean
        get() = item.joinsSeries && item.isMoved
}

internal data class SourceMigrationReviewMember(
    val member: SourceMigrationSessionGroupMember,
    val title: String,
    val cover: EntryCover,
    val sourceName: String,
)

internal data class SourceMigrationReviewState(
    val isLoaded: Boolean = false,
    val session: SourceMigrationSession? = null,
    val originSourceName: String = "",
    val groups: List<SourceMigrationReviewGroup> = emptyList(),
    val filter: SourceMigrationReviewFilter = SourceMigrationReviewFilter.ALL,
    val actionInProgress: Boolean = false,
    /** Replacements can't be searched for until the device is online again. */
    val isOffline: Boolean = false,
    val discardCompleted: Boolean = false,
) {
    val visibleGroups: List<SourceMigrationReviewGroup>
        get() = groups.mapNotNull { group ->
            when (filter) {
                SourceMigrationReviewFilter.ALL -> group
                SourceMigrationReviewFilter.READY -> group.filtered { mapping ->
                    mapping.item.state == SourceMigrationItemState.READY
                }
                SourceMigrationReviewFilter.FOUND -> group.filtered { mapping ->
                    mapping.item.targetTitle != null && mapping.item.state !in SEARCHING_STATES
                }
                SourceMigrationReviewFilter.SEARCHING -> group.filtered { mapping ->
                    mapping.item.state in SEARCHING_STATES
                }
                SourceMigrationReviewFilter.NEEDS_REVIEW -> group.filtered { mapping ->
                    mapping.item.state in REVIEW_STATES
                }
                SourceMigrationReviewFilter.NO_MATCH -> group.filtered { mapping ->
                    mapping.item.targetTitle == null && mapping.item.state !in SEARCHING_STATES
                }
                SourceMigrationReviewFilter.JOINED -> group.filtered { mapping -> mapping.hasJoined }
                SourceMigrationReviewFilter.NOT_MOVED -> group.filtered { mapping -> mapping.item.state in LEFT_STATES }
            }
        }

    val joinedCount: Int
        get() = groups.sumOf { group -> group.mappings.count { it.hasJoined } }

    val notMovedCount: Int
        get() = groups.sumOf { group -> group.mappings.count { it.item.state in LEFT_STATES } }

    val foundCount: Int
        get() = groups.sumOf { group ->
            group.mappings.count { mapping ->
                mapping.item.targetTitle != null && mapping.item.state !in SEARCHING_STATES
            }
        }

    val readyCount: Int
        get() = groups.sumOf { group ->
            group.mappings.count { mapping -> mapping.item.state == SourceMigrationItemState.READY }
        }

    val searchingCount: Int
        get() = groups.sumOf { group ->
            group.mappings.count { mapping -> mapping.item.state in SEARCHING_STATES }
        }

    val needsReviewCount: Int
        get() = groups.sumOf { group -> group.mappings.count { it.item.state in REVIEW_STATES } }

    val noMatchCount: Int
        get() = groups.sumOf { group ->
            group.mappings.count { mapping ->
                mapping.item.targetTitle == null && mapping.item.state !in SEARCHING_STATES
            }
        }

    val unresolvedCount: Int
        get() = session?.items.orEmpty().count { item ->
            item.selectedTargetEntryId == null && item.state in REDISCOVERABLE_STATES
        }

    private fun SourceMigrationReviewGroup.filtered(
        predicate: (SourceMigrationReviewMapping) -> Boolean,
    ): SourceMigrationReviewGroup? {
        val filteredMappings = mappings.filter(predicate)
        return copy(
            mappings = filteredMappings,
            notSelectedMembers = emptyList(),
        ).takeIf { filteredMappings.isNotEmpty() }
    }

    private companion object {
        val SEARCHING_STATES = setOf(
            SourceMigrationItemState.DISCOVERY_QUEUED,
            SourceMigrationItemState.DISCOVERING,
        )

        val REVIEW_STATES = setOf(
            SourceMigrationItemState.NEEDS_REVIEW,
            SourceMigrationItemState.DISCOVERY_FAILED,
            SourceMigrationItemState.CONFLICT,
            SourceMigrationItemState.EXECUTION_FAILED,
            SourceMigrationItemState.APPLIED_INCOMPLETE,
        )

        /** An entry an extension couldn't move. */
        val LEFT_STATES = setOf(
            SourceMigrationItemState.CONFLICT,
            SourceMigrationItemState.EXECUTION_FAILED,
            SourceMigrationItemState.CANCELLED,
        )

        val REDISCOVERABLE_STATES = setOf(
            SourceMigrationItemState.NO_MATCH,
            SourceMigrationItemState.DISCOVERY_FAILED,
            SourceMigrationItemState.CONFLICT,
        )
    }
}
