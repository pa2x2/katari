package eu.kanade.tachiyomi.ui.entry.chapters

import androidx.compose.runtime.Immutable
import app.katari.entry.interactions.download.EntryDownloadState
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.ChapterGroupTitle
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

@Immutable
sealed class EntryChapterList {
    @Immutable
    data class MemberHeader(
        val entryId: Long,
        val title: String,
        /** Null when every member comes from one source. */
        val sourceName: String?,
        val childCount: Int,
        val unreadCount: Int,
        val expanded: Boolean,
        /** When the title's newest chapter came out, in a merge of parts; null when it has no dated chapter. */
        val lastNewAt: Long?,
        /** Why the title's last refresh failed, until one succeeds. */
        val failure: EntryMergeVersionFailure?,
    ) : EntryChapterList()

    /** Heads a versions merge's chapters with the titles it holds, which it lists when [expanded]. */
    @Immutable
    data class VersionsHeader(
        val versions: List<EntryMergeVersion>,
        val expanded: Boolean,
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

    @Immutable
    data class Item(
        val chapter: EntryChapter,
        val entry: Entry,
        val downloadState: EntryDownloadState,
        val selected: Boolean = false,
    ) : EntryChapterList() {
        val id = chapter.id
        val isDownloaded = downloadState == EntryDownloadState.DOWNLOADED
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

/** One title of a versions merge, as the versions header shows it. */
@Immutable
data class EntryMergeVersion(
    val entryId: Long,
    /** Its source's name, or its own title when every title comes from one source. */
    val name: String,
    /** Its chapter with the highest number, which says how far it reaches; null without numbered chapters. */
    val latest: EntryChapter?,
    /** When its newest chapter came out; null when none is dated. */
    val lastNewAt: Long?,
    /** The title last read from, whose copies the list shows first. */
    val reading: Boolean,
    /** The title that reaches furthest. */
    val newest: Boolean,
    /** Why its last refresh failed, until one succeeds; null while it refreshes fine. */
    val failure: EntryMergeVersionFailure?,
)

@Immutable
data class EntryMergeVersionFailure(val error: String?, val at: Long)
