package eu.kanade.tachiyomi.ui.entry.merge

import androidx.compose.runtime.Immutable
import app.katari.entry.interactions.merge.EntryMergeEditReference
import app.katari.entry.interactions.merge.EntryMergeEditorEntryReference
import eu.kanade.presentation.entry.components.MergeEditorLock
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.domain.entry.model.Entry

/** The merge sheet an entry screen shows for the merge the entry is in. */
sealed interface EntryMergeSheet {
    /** The titles merged entry [entryTitle] holds, to look at and open; [targetId] is its Root. */
    data class Titles(
        val entryTitle: String,
        val entryType: EntryType,
        val targetId: Long,
        val titles: ImmutableList<MergedTitle>,
    ) : EntryMergeSheet

    data class Manage(
        val editReference: EntryMergeEditReference,
        val targetId: Long,
        val savedTargetId: Long,
        val targetLocked: Boolean,
        val lock: MergeEditorLock?,
        val members: ImmutableList<MergeMember>,
        val removableIds: ImmutableList<Long> = persistentListOf(),
        val libraryRemovalIds: ImmutableList<Long> = persistentListOf(),
        /** Titles another merge holds that move into this one on save. */
        val movingHereIds: ImmutableList<Long> = persistentListOf(),
    ) : EntryMergeSheet
}

@Immutable
data class MergeMember(
    val id: Long,
    val reference: EntryMergeEditorEntryReference,
    val entry: Entry,
    val subtitle: String,
    val removable: Boolean,
    val locked: Boolean,
)

@Immutable
data class MergedTitle(
    val member: MergeMember,
    val chapterCount: Int,
    val unreadCount: Int,
)
