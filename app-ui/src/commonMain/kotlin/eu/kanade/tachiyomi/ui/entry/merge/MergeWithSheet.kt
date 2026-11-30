package eu.kanade.tachiyomi.ui.entry.merge

import app.katari.entry.interactions.merge.EntryMergeEditReference
import app.katari.entry.interactions.merge.EntryMergeEditorEntryReference
import eu.kanade.presentation.entry.components.LikelyMergeTarget
import eu.kanade.presentation.entry.components.MergeEditorEntry
import eu.kanade.presentation.entry.components.MergeEditorLock
import eu.kanade.presentation.entry.components.MergeTarget
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.domain.entry.model.Entry

/** The sheet Merge with… shows: picking the library entry to merge a title with, then the merge that makes. */
sealed interface MergeWithSheet {
    data class SelectTarget(
        val entry: Entry,
        /** The title's source, under the picker's header. */
        val sourceName: String,
        val query: String = "",
        /** Every library entry the title can join, A to Z. */
        val targets: ImmutableList<MergeTarget>,
        /** [targets] the query matches, best match first. */
        val visibleTargets: ImmutableList<MergeTarget>,
        /** The targets that look like the same work, best first; null while they are still being looked for. */
        val likely: ImmutableList<LikelyMergeTarget>? = null,
    ) : MergeWithSheet {
        val visibleLikely: List<LikelyMergeTarget>?
            get() = likely?.filter { match -> visibleTargets.any { it.id == match.target.id } }

        val visibleOthers: List<MergeTarget>
            get() {
                val likelyIds = likely.orEmpty().mapTo(mutableSetOf()) { it.target.id }
                return visibleTargets.filter { it.id !in likelyIds }
            }
    }

    data class Edit(
        val entry: Entry,
        val editReference: EntryMergeEditReference,
        val targetId: Long,
        val targetReference: EntryMergeEditorEntryReference,
        val targetLocked: Boolean,
        val lock: MergeEditorLock?,
        val entries: ImmutableList<MergeEditorEntry>,
        val referencesById: Map<Long, EntryMergeEditorEntryReference>,
        val removedIds: Set<Long>,
        val libraryRemovalIds: Set<Long>,
    ) : MergeWithSheet {
        val enabled: Boolean
            get() = entries.count { it.id !in (removedIds + libraryRemovalIds) } > 1
    }
}
