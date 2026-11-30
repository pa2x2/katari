package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Immutable
import app.katari.entry.interactions.merge.EntryMergeEditorProjection
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** What a merged entry's source supplies to the merge being edited. */
@Immutable
data class MergeEditorLock(
    val sourceName: String,
    /** Titles the source lists that another merge holds. */
    val takenEntries: ImmutableList<MergeEditorTakenEntry>,
)

/** A title the merged entry's source lists that another merge holds. */
@Immutable
data class MergeEditorTakenEntry(
    val entry: MergeEditorEntry,
    /** The merged entry holding [entry]. */
    val holderId: Long,
    val holderTitle: String,
    /** Whether the holder stops being merged once [entry] leaves it, as it would keep only one title. */
    val holderDissolves: Boolean,
)

/** The lock on this editor's merge, or null when it isn't a merged entry's merge. */
fun EntryMergeEditorProjection.toMergeEditorLock(sourceName: (sourceId: Long) -> String): MergeEditorLock? {
    if (!targetLocked) return null
    val root = entries.firstOrNull { it.reference == target } ?: return null
    return MergeEditorLock(
        sourceName = sourceName(root.entry.source),
        takenEntries = takenEntries
            .map { taken ->
                MergeEditorTakenEntry(
                    entry = MergeEditorEntry(
                        id = taken.entry.id,
                        entry = taken.entry,
                        subtitle = sourceName(taken.entry.source),
                    ),
                    holderId = taken.holder.id,
                    holderTitle = taken.holder.displayTitle,
                    holderDissolves = taken.holderTitleCount <= 2,
                )
            }
            .toImmutableList(),
    )
}
