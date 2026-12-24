package eu.kanade.tachiyomi.ui.entry.merge

import androidx.compose.runtime.Immutable
import app.katari.entry.interactions.merge.EntryMergeEditorEntryReference
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.domain.entry.model.Entry

/** The merge sheet an entry screen shows for the merge the entry is in. */
sealed interface EntryMergeSheet {
    /** The titles merged entry [entryTitle] holds, to look at and open; [targetId] is its main title. */
    data class Titles(
        val entryTitle: String,
        val entryType: EntryType,
        val targetId: Long,
        val titles: ImmutableList<MergedTitle>,
    ) : EntryMergeSheet

    data class Manage(val edit: MergeEdit) : EntryMergeSheet
}

@Immutable
data class MergeMember(
    val id: Long,
    val reference: EntryMergeEditorEntryReference,
    val entry: Entry,
    /** Its own name, rather than the merged entry's. */
    val title: String,
    val subtitle: String,
    val isSourceMissing: Boolean,
    val removable: Boolean,
    val locked: Boolean,
)

@Immutable
data class MergedTitle(
    val member: MergeMember,
    val chapterCount: Int,
    val unreadCount: Int,
)
