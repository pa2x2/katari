package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Immutable
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.domain.entry.model.DuplicateMatchReason
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.domain.source.service.SourceInfoNames

@Immutable
data class MergeTarget(
    val id: Long,
    val searchableTitle: String,
    val isMerged: Boolean,
    val memberEntries: ImmutableList<Entry>,
    val categoryIds: List<Long>,
    val entry: MergeEditorEntry,
) : MergeSearchTarget {
    override val mergeSearchTitle: String
        get() = entry.title

    override val mergeSearchableTitle: String
        get() = searchableTitle
}

/** A library entry that looks like the title being merged, and what about it matched. */
@Immutable
data class LikelyMergeTarget(
    val target: MergeTarget,
    val reasons: List<DuplicateMatchReason>,
)

fun buildMergeTargets(
    libraryItems: List<LibraryItem>,
    sourceNames: SourceInfoNames,
    entryType: EntryType? = null,
    excludedEntryIds: Set<Long> = emptySet(),
    excludeMerged: Boolean = false,
): ImmutableList<MergeTarget> {
    return libraryItems.mapNotNull { item ->
        if (excludeMerged && item.isMerged) return@mapNotNull null
        if (entryType != null && item.entry.type != entryType) {
            return@mapNotNull null
        }
        if (entryType != null && item.memberEntries.any { it.type != entryType }) {
            return@mapNotNull null
        }
        if (item.memberEntryIds.any { it.id in excludedEntryIds }) {
            return@mapNotNull null
        }
        MergeTarget(
            id = item.entry.id,
            searchableTitle = item.memberEntries.flatMap { memberEntry ->
                listOfNotNull(memberEntry.title, memberEntry.displayName)
            }
                .distinct()
                .joinToString(" "),
            isMerged = item.isMerged,
            memberEntries = item.memberEntries.toImmutableList(),
            categoryIds = item.categories,
            entry = MergeEditorEntry(
                id = item.entry.id,
                entry = item.entry,
                subtitle = mergedSourceNames(item.sources.map { sourceNames.of(it.id) }),
                titleCount = if (item.isMerged) item.memberEntries.size else 1,
            ),
        )
    }.toImmutableList()
}
