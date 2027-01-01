package app.katari.entry.interactions.child

import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.ChapterGroupTitle
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryChapterGroup
import tachiyomi.domain.entry.service.MergedReading
import tachiyomi.domain.entry.service.isSourceMergedShow

data class EntryChildListRequest(
    val entry: Entry,
    val chapters: List<EntryChapter>,
    val reading: MergedReading,
    val memberIds: List<Long> = chapters.map(EntryChapter::entryId).distinct(),
    val memberTitleById: Map<Long, String> = emptyMap(),
    val fallbackTitle: String = entry.displayTitle,
    /** Whether the list marks where chapters are missing or hidden. */
    val includeGaps: Boolean = true,
    /** The groups the members' chapters belong to, each member's in reading order. */
    val chapterGroups: List<EntryChapterGroup> = emptyList(),
    /**
     * Every chapter before the filters, which tells a group with no chapters yet from one whose chapters are hidden and
     * keeps the sections where they are whatever the filters hide.
     */
    val allChapters: List<EntryChapter> = chapters,
    /** The members whose last refresh failed. */
    val failedMemberIds: Set<Long> = emptySet(),
) {
    /**
     * Whether a merge of parts lists [memberId] given the [shown] chapters the filters leave it: a title with none yet
     * still gets its header, which says so and shows a failed refresh, while one whose chapters are all hidden doesn't.
     * A show its source splits into seasons never gets chapters, so its header only shows a failed refresh.
     */
    fun listsMember(memberId: Long, shown: List<EntryChapter>): Boolean = when {
        shown.isNotEmpty() -> true
        entry.isSourceMergedShow(memberId) -> memberId in failedMemberIds
        else -> allChapters.none { it.entryId == memberId }
    }
}

/** Where a child was left part way through. */
sealed interface EntryChildProgressLabel {
    /** How far through the child that is, 0..1; null where it isn't known. */
    val fraction: Float?

    /** [durationMs] is null until the child was played with a known length. */
    data class Playback(val positionMs: Long, val durationMs: Long?) : EntryChildProgressLabel {
        override val fraction: Float?
            get() = durationMs?.let { (positionMs.toFloat() / it).coerceIn(0f, 1f) }
    }

    /** [page] counts from 1; [pageCount] is null until the child was opened with its pages known. */
    data class Page(val page: Long, val pageCount: Long?) : EntryChildProgressLabel {
        override val fraction: Float?
            get() = pageCount?.let { (page.toFloat() / it).coerceAtMost(1f) }
    }

    data class Resource(
        val resource: StringResource,
        val args: List<Any> = emptyList(),
        override val fraction: Float? = null,
    ) : EntryChildProgressLabel
}

data class EntryChildProgressRequest(
    val entry: Entry,
    val chapters: List<EntryChapter>,
    val memberIds: List<Long> = chapters.map(EntryChapter::entryId).distinct(),
)

data class EntryChildListDisplay(
    val rows: List<EntryChildListRow>,
    val aggregateMissingCount: Int,
)

sealed interface EntryChildListRow {
    data class MemberHeader(
        val entryId: Long,
        val title: String,
    ) : EntryChildListRow

    /**
     * Heads one [section] of a member's chapters; a null [title] is a run of chapters in no group. A section whose
     * chapters the filters hide all has none; one followed by no chapters has none yet.
     */
    data class GroupHeader(
        val section: ChapterGroupId,
        val title: ChapterGroupTitle?,
    ) : EntryChildListRow

    data class MissingCount(
        val id: String,
        val count: Int,
    ) : EntryChildListRow

    /** Stands where the filters hide [count] of a section's chapters, whether or not their numbers leave a gap. */
    data class HiddenCount(
        val id: String,
        val count: Int,
    ) : EntryChildListRow

    /** A chapter, and in a versions merge the other titles' copies of it, which the row unfolds. */
    data class Child(
        val chapter: EntryChapter,
        val otherVersions: List<EntryChapter> = emptyList(),
    ) : EntryChildListRow
}
