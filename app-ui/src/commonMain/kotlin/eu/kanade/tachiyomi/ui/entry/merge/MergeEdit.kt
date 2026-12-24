package eu.kanade.tachiyomi.ui.entry.merge

import androidx.compose.runtime.Immutable
import app.katari.entry.interactions.merge.EntryMergeCommitIntent
import app.katari.entry.interactions.merge.EntryMergeEditReference
import app.katari.entry.interactions.merge.EntryMergeEditorEntryReference
import eu.kanade.presentation.entry.components.MergeEditorEntry
import eu.kanade.presentation.entry.components.MergeEditorLock
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.mergeKind

/**
 * A merge being edited in a Merge or Manage merge sheet: its titles in the order the sheet lists them, which one is the
 * main title, and which leave. Every change returns the edit it makes; the screen showing the sheet keeps the latest,
 * and [commitIntent] saves it.
 */
@Immutable
data class MergeEdit(
    val editReference: EntryMergeEditReference,
    val titles: ImmutableList<MergeEditTitle>,
    val mainId: Long,
    /** The merged entry's source supplies the main title, so it stays the main one and on top. */
    val mainLocked: Boolean,
    /** The title the merged entry's name, notes and settings came from, which gets them back when it's unmerged. */
    val ownerId: Long,
    val lock: MergeEditorLock?,
    /** Titles another merge holds that move into this one on save. */
    val movingHereIds: ImmutableSet<Long> = persistentSetOf(),
    /**
     * The merged entry's own name, which stays with it whichever title is the main one; null for a merge not made yet,
     * whose name is its main title's.
     */
    val keptName: String?,
    /**
     * The merged entry's chapter list settings (sort, filters, merge kind), which it keeps whichever title is the main
     * one; null for a merge not made yet, which takes its main title's.
     */
    val keptChapterFlags: Long?,
    /** The sheet lists the stored order reversed, as a source's merge sorted newest first shows it. */
    val listedReversed: Boolean = false,
    /** Why the last save didn't go through; null before one failed. */
    val notice: MergeEditNotice? = null,
    private val openedOrder: List<Long> = titles.map(MergeEditTitle::id),
    private val openedMainId: Long = mainId,
) {
    val main: MergeEditTitle
        get() = titles.first { it.id == mainId }

    /** The name the merged entry shows: its own, else its main title's. An owner that leaves takes it along. */
    val name: String
        get() = when {
            !exists -> main.entry.entry.displayTitle
            ownerLeaves -> main.entry.title
            else -> keptName ?: main.entry.entry.title
        }

    /** Whether the merge exists already, rather than being made by this edit. */
    val exists: Boolean
        get() = titles.any { it.inMerge }

    private val ownerLeaves: Boolean
        get() = titles.any { it.id == ownerId && it.leaving != null }

    /** The merge goes on as it was under another main title. */
    val keepsUnderNewMain: Boolean
        get() = exists && mainId != openedMainId && !ownerLeaves

    /** Something changed since the sheet opened, so closing it would lose that. */
    val edited: Boolean
        get() = titles.any { it.leaving != null } ||
            movingHereIds.isNotEmpty() ||
            mainId != openedMainId ||
            titles.map(MergeEditTitle::id) != openedOrder

    /** Saving changes the merge: something was edited, or titles join it, as they do when the merge is made. */
    val hasChanges: Boolean
        get() = edited || titles.any { !it.inMerge }

    private val staying: List<MergeEditTitle>
        get() = titles.filter { it.leaving == null }

    /** Saving leaves only the main title, so it unmerges the merge. */
    val unmerges: Boolean
        get() = exists && staying.size + movingHereIds.size < 2

    /** Too few titles are left to make a merge. */
    val tooFewToMerge: Boolean
        get() = !exists && staying.size < 2

    val canConfirm: Boolean
        get() = hasChanges && !tooFewToMerge

    val leavingMergeCount: Int
        get() = titles.count { it.leaving == MergeLeaving.Merge }

    val leavingLibraryCount: Int
        get() = titles.count { it.leaving == MergeLeaving.Library }

    private val chapterSettings: Entry
        get() = main.entry.entry.let { main -> keptChapterFlags?.let { main.copy(chapterFlags = it) } ?: main }

    /** How the staying titles relate, which decides what their order means. */
    val kind: MergeKind
        get() = chapterSettings.mergeKind(staying.map { it.entry.entry })

    /**
     * The title reading starts from in a merge of parts: the merged entry reads a merge a user made from the top, or
     * from the bottom while its chapter list sorts newest first, and a merge its source supplies from its main title.
     * Null for versions, where the title read last decides.
     */
    val readFirstId: Long?
        get() {
            if (staying.size < 2 || kind == MergeKind.VERSIONS) return null
            return when {
                mainLocked -> mainId
                chapterSettings.sortDescending() -> staying.last().id
                else -> staying.first().id
            }
        }

    /** The edit with [from]'s title moved to [to], unless the source keeps either place. */
    fun moved(from: Int, to: Int): MergeEdit {
        if (from !in titles.indices || to !in titles.indices || from == to) return this
        if (titles[from].locked || (mainLocked && titles[to].id == mainId)) return this
        val reordered = titles.toMutableList().apply { add(to, removeAt(from)) }
        return copy(titles = reordered.toImmutableList())
    }

    /** Where [id]'s title can move among the titles it can pass: every title, or all but the main one the source keeps on top. */
    fun movableRange(id: Long): IntRange? {
        val title = titles.firstOrNull { it.id == id } ?: return null
        if (title.locked || titles.size < 2) return null
        return (if (mainLocked) 1 else 0)..titles.lastIndex
    }

    fun withMain(id: Long): MergeEdit {
        if (mainLocked || titles.none { it.id == id }) return this
        return copy(mainId = id, titles = titles.updated(id) { it.copy(leaving = null) })
    }

    /** Marks [id]'s title to leave the merge, or keeps it after all. */
    fun withLeavingToggled(id: Long): MergeEdit {
        val title = titles.firstOrNull { it.id == id } ?: return this
        if (!title.removable || id == mainId) return this
        return copy(
            titles = titles.updated(id) { it.copy(leaving = if (it.leaving == null) MergeLeaving.Merge else null) },
        )
    }

    /** Whether [id]'s title, marked to leave the merge, leaves the library too. */
    fun withLeavingLibrary(id: Long, leavesLibrary: Boolean): MergeEdit {
        val title = titles.firstOrNull { it.id == id } ?: return this
        if (title.leaving == null || !title.removableFromLibrary) return this
        return copy(
            titles = titles.updated(id) {
                it.copy(leaving = if (leavesLibrary) MergeLeaving.Library else MergeLeaving.Merge)
            },
        )
    }

    fun withMovingHereToggled(id: Long): MergeEdit {
        if (lock?.takenEntries?.none { it.entry.id == id } != false) return this
        val toggled = if (id in movingHereIds) movingHereIds - id else movingHereIds + id
        return copy(movingHereIds = toggled.toImmutableSet())
    }

    /** [titles] in the order the merge stores them. */
    val storedOrder: List<MergeEditTitle>
        // Reversing the listed order again, the main title kept on top, gives back the stored order
        get() = if (listedReversed) listOf(main) + titles.filter { it.id != mainId }.asReversed() else titles

    /** Whether [stored], the same merge as it is stored now, is already what saving this edit would make. */
    fun makes(stored: MergeEdit): Boolean =
        stored.titles.all { it.inMerge } &&
            movingHereIds.isEmpty() &&
            mainId == stored.mainId &&
            storedOrder.filter { it.leaving == null }.map(MergeEditTitle::id) ==
            stored.storedOrder.map(MergeEditTitle::id)

    fun commitIntent(): EntryMergeCommitIntent {
        return EntryMergeCommitIntent(
            editReference = editReference,
            target = main.reference,
            orderedEntries = storedOrder.map(MergeEditTitle::reference),
            removedEntries = titles.referencesLeaving(MergeLeaving.Merge),
            libraryRemovalEntries = titles.referencesLeaving(MergeLeaving.Library),
            claimedEntryIds = movingHereIds,
        )
    }
}

/** Why a [MergeEdit] couldn't be saved, which its sheet says. */
enum class MergeEditNotice {
    /** Its titles or their merges changed while it was open, and it now shows them as they are. */
    TITLES_CHANGED,

    /** Saving failed, though nothing about the titles changed. */
    NOT_SAVED,
}

/** A title in a [MergeEdit]. */
@Immutable
data class MergeEditTitle(
    val reference: EntryMergeEditorEntryReference,
    val entry: MergeEditorEntry,
    /** In the merge already, rather than joining it with this edit. */
    val inMerge: Boolean,
    val removable: Boolean,
    val removableFromLibrary: Boolean,
    /** Supplied by the merged entry's source, so it can't be moved, removed or made the main title. */
    val locked: Boolean,
    /** How many chapters it has, null where they aren't stored, such as a title from Browse. */
    val chapterCount: Int?,
    /** Its first two chapters as its chapter list shows them, for the preview of the merged chapter list. */
    val previewChapters: ImmutableList<String>,
    val leaving: MergeLeaving? = null,
) {
    val id: Long
        get() = entry.id
}

enum class MergeLeaving {
    /** Leaves the merge and stays in the library. */
    Merge,

    /** Leaves the merge and the library, which deletes its downloads. */
    Library,
}

private inline fun List<MergeEditTitle>.updated(
    id: Long,
    transform: (MergeEditTitle) -> MergeEditTitle,
): ImmutableList<MergeEditTitle> = map { if (it.id == id) transform(it) else it }.toImmutableList()

private fun List<MergeEditTitle>.referencesLeaving(leaving: MergeLeaving): Set<EntryMergeEditorEntryReference> =
    filter { it.leaving == leaving }.mapTo(linkedSetOf(), MergeEditTitle::reference)
