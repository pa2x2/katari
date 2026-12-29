package eu.kanade.tachiyomi.ui.entry.chapters

import androidx.compose.runtime.Immutable
import app.katari.entry.interactions.download.EntryDownloadState
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.ChapterGroupTitle
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.source.service.SourceFix
import tachiyomi.source.local.server.FilePlace

@Immutable
sealed class EntryChapterList {
    @Immutable
    data class MemberHeader(
        val entryId: Long,
        val title: String,
        /** Null when every member comes from one source. */
        val sourceName: String?,
        /** Null on the show its source splits into seasons, which hold its chapters. */
        val childCount: Int?,
        val unreadCount: Int,
        val expanded: Boolean,
        /** When the title's newest chapter that isn't locked came out, in a merge of parts; null when none is dated. */
        val lastNewAt: Long?,
        /** Why the title's last refresh failed, until one succeeds. */
        val failure: EntryMergeVersionFailure?,
    ) : EntryChapterList()

    /**
     * Heads one group of chapters; a null [title] is a run of chapters in no group, and a [childCount] of 0 a group with no
     * chapters yet. A [nested] header sits inside its merged member's card.
     */
    @Immutable
    data class GroupHeader(
        val group: ChapterGroupId,
        val title: ChapterGroupTitle?,
        val childCount: Int,
        val unreadCount: Int,
        val expanded: Boolean,
        val nested: Boolean,
    ) : EntryChapterList()

    @Immutable
    data class MissingCount(
        val id: String,
        val count: Int,
    ) : EntryChapterList()

    /** Stands where the filters hide [count] chapters. */
    @Immutable
    data class HiddenCount(
        val id: String,
        val count: Int,
    ) : EntryChapterList()

    @Immutable
    data class Item(
        val chapter: EntryChapter,
        val entry: Entry,
        val downloadState: EntryDownloadState,
        val selected: Boolean = false,
        /** Where the chapter's file is, in a local title that isn't all here; null in any other. */
        val place: FilePlace? = null,
    ) : EntryChapterList() {
        val id = chapter.id
        val isDownloaded = downloadState.isOnDevice
    }
}

/**
 * How a chapter row of a versions merge stands among the titles' copies of its chapter. [sourceName] ends the row's date
 * line: on a chapter whose copy comes from another title than the one being read, and on every unfolded copy.
 */
@Immutable
data class EntryChapterVersionRow(
    /** The other titles' copies the row unfolds; 0 on an unfolded copy's own row. */
    val otherCount: Int,
    val expanded: Boolean,
    val sourceName: String?,
    /** A copy unfolded under its chapter's row. */
    val unfolded: Boolean,
)

/** One title of a versions merge, as the list of versions above its chapters shows it. */
@Immutable
data class EntryMergeVersion(
    val entryId: Long,
    /** Its source's name, or its own title when every title comes from one source. */
    val name: String,
    /** Its chapter with the highest number, which says how far it reaches; null without numbered chapters. */
    val latest: EntryChapter?,
    /** When its newest chapter that isn't locked came out; null when none is dated. */
    val lastNewAt: Long?,
    /** The title last read from, whose copies the list shows first. */
    val reading: Boolean,
    /** Why its last refresh failed, until one succeeds; null while it refreshes fine. */
    val failure: EntryMergeVersionFailure?,
)

@Immutable
data class EntryMergeVersionFailure(
    val error: String?,
    val at: Long,
    /** What its source needs of the person first; null too when it failed elsewhere than on the entry's page. */
    val fix: SourceFix? = null,
)
