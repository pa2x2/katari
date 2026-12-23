package app.katari.entry.interactions.lifecycle.profile

import app.katari.entry.interactions.child.EntryChildProgressLabel
import app.katari.entry.interactions.lifecycle.EntryLifecycleConsequenceFailure
import tachiyomi.domain.entry.model.Entry

interface EntryProfileMoveFeature {
    /** False where entries can't be moved between profiles; screens then hide the move. */
    val isOffered: Boolean

    suspend fun preview(request: EntryProfileMoveRequest): EntryProfileMovePreview

    /** [resolutions] answers each of [EntryProfileMovePreview.questions], by its source entry's ID. */
    suspend fun execute(
        preview: EntryProfileMovePreview,
        resolutions: Map<Long, EntryProfileMoveConflictResolution>,
    ): EntryProfileMoveResult
}

data class EntryProfileMoveRequest(
    val sourceProfileId: Long,
    val destinationProfileId: Long,
    val destinationCategoryId: Long?,
    val selectedVisibleEntryIds: List<Long>,
)

data class EntryProfileMoveGroup(
    val entries: List<Entry>,
)

/** A title both profiles have. The readings are how far each profile got in its copy. */
data class EntryProfileMoveConflict(
    val sourceEntry: Entry,
    val destinationEntry: Entry,
    val destinationMergeAffected: Boolean = false,
    val sourceReading: EntryCopyReading = EntryCopyReading.None,
    val destinationReading: EntryCopyReading = EntryCopyReading.None,
) {
    val sourceIsFurther: Boolean get() = sourceReading > destinationReading

    /**
     * Whether the person has to choose between the copies. A copy the other profile only opened once, neither in its
     * library nor started, holds nothing to lose, so the moved one replaces it.
     */
    val needsAnswer: Boolean
        get() = destinationEntry.favorite || destinationMergeAffected || destinationReading.hasTrace
}

/**
 * How far a profile got in its copy of a title: [consumedCount] of [totalCount] children finished, and the
 * [furthestStarted] of those left part way through. [hasTrace] also counts what was read and marked unread since.
 */
data class EntryCopyReading(
    val consumedCount: Int,
    val totalCount: Int,
    val furthestStarted: EntryChildProgressLabel?,
    val hasTrace: Boolean,
) : Comparable<EntryCopyReading> {
    val isFinished: Boolean get() = totalCount > 0 && consumedCount == totalCount

    override fun compareTo(other: EntryCopyReading): Int = compareValuesBy(
        this,
        other,
        EntryCopyReading::consumedCount,
        { it.furthestStarted != null },
        { it.furthestStarted?.fraction ?: 0f },
    )

    companion object {
        val None = EntryCopyReading(consumedCount = 0, totalCount = 0, furthestStarted = null, hasTrace = false)
    }
}

data class EntryProfileMovePreview(
    val request: EntryProfileMoveRequest,
    val reference: EntryProfileMoveReference,
    val groups: List<EntryProfileMoveGroup>,
    val conflicts: List<EntryProfileMoveConflict>,
) {
    /** The conflicts the person has to settle before the move. */
    val questions: List<EntryProfileMoveConflict> = conflicts.filter(EntryProfileMoveConflict::needsAnswer)
}

enum class EntryProfileMoveConflictResolution {
    KEEP_SOURCE,
    OVERWRITE_DESTINATION,
    KEEP_DESTINATION_REMOVE_SOURCE,
}

data class EntryProfileMoveResult(
    val movedSelectedItemCount: Int,
    val skippedSelectedItemCount: Int,
    val consequenceFailures: List<EntryLifecycleConsequenceFailure> = emptyList(),
)

/** Opaque state a preview carries into [EntryProfileMoveFeature.execute]. */
interface EntryProfileMoveReference
