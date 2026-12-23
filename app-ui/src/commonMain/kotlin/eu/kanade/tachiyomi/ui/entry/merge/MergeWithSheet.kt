package eu.kanade.tachiyomi.ui.entry.merge

import eu.kanade.presentation.entry.components.LikelyMergeTarget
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
        /** The library entry the title joins. */
        val target: Entry,
        /** The categories the title gets where it isn't in the library yet. */
        val categoryIds: List<Long>,
        val edit: MergeEdit,
    ) : MergeWithSheet
}
