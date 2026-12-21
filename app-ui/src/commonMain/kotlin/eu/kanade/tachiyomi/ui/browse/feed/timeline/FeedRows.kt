package eu.kanade.tachiyomi.ui.browse.feed.timeline

import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.SourceFeedGap
import eu.kanade.domain.source.model.SourceFeedNewItems

/** One row of a feed as drawn: an item, a gap below the item it follows, or the line above the first seen item. */
internal sealed interface FeedRow {
    val key: String

    data class Item(val ref: FeedItemRef) : FeedRow {
        override val key: String = ref.rowKey()
    }

    data class Gap(val gap: SourceFeedGap) : FeedRow {
        override val key: String = "feed-gap-${gap.after.rowKey()}"
    }

    data object SeenDivider : FeedRow {
        override val key: String = "feed-seen-divider"
    }
}

// Releases of one entry share its id, so a source's key tells them apart
internal fun FeedItemRef.rowKey(): String = listOfNotNull("feed", type.name, id, key).joinToString("-")

/** The divider is left out at the top, where nothing is new, and right below a gap, which already marks the boundary. */
internal fun feedRows(
    itemRefs: List<FeedItemRef>,
    gaps: List<SourceFeedGap>,
    newItems: SourceFeedNewItems?,
): List<FeedRow> {
    val gapsByItem = gaps.associateBy(SourceFeedGap::after)
    return buildList(itemRefs.size + gaps.size + 1) {
        itemRefs.forEachIndexed { index, ref ->
            if (index > 0 && ref == newItems?.firstSeen && lastOrNull() !is FeedRow.Gap) add(FeedRow.SeenDivider)
            add(FeedRow.Item(ref))
            gapsByItem[ref]?.let { add(FeedRow.Gap(it)) }
        }
    }
}

/** How many rows come above the line over the first seen item: the new items and the gaps among them. */
internal fun List<FeedRow>.newRowCount(newItems: SourceFeedNewItems?): Int {
    val firstSeen = newItems?.takeUnless { it.viewed }?.firstSeen ?: return 0
    return indexOfFirst { it == FeedRow.SeenDivider || (it is FeedRow.Item && it.ref == firstSeen) }.coerceAtLeast(0)
}
