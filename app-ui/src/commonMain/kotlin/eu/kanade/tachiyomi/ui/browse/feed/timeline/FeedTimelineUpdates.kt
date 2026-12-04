package eu.kanade.tachiyomi.ui.browse.feed.timeline

import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.SourceFeedGap
import eu.kanade.domain.source.model.SourceFeedNewItems
import eu.kanade.domain.source.model.SourceFeedTimeline

/*
 * How pages of a chronological listing join a saved timeline. The listing is newest first, and new uploads push
 * everything down while a feed catches up, so a page loaded later can repeat items an earlier page already brought.
 * Items already in the timeline are therefore skipped wherever they appear, never added twice.
 */

internal data class TimelineUpdate(
    val timeline: SourceFeedTimeline,
    val addedCount: Int,
    /** The gap left open after this page, or null when there is nothing more to load into it. */
    val gap: SourceFeedGap?,
)

/**
 * The first page of a refresh. Its items go above the timeline; when none of them is already there, the rest of the
 * listing down to the timeline is still missing, so a gap opens below them.
 */
internal fun SourceFeedTimeline.withRefreshPage(pageRefs: List<FeedItemRef>, nextPageKey: Long?): TimelineUpdate {
    val existing = resolvedItems()
    if (existing.isEmpty()) {
        return TimelineUpdate(
            SourceFeedTimeline.fromItems(pageRefs.distinct(), nextPageKey),
            addedCount = 0,
            gap = null,
        )
    }

    val existingSet = existing.toHashSet()
    val overlapIndex = pageRefs.indexOfFirst { it in existingSet }
    val newRefs = (if (overlapIndex >= 0) pageRefs.take(overlapIndex) else pageRefs).distinct()
    if (newRefs.isEmpty()) return TimelineUpdate(this, addedCount = 0, gap = null)

    val gap = if (overlapIndex < 0 && nextPageKey != null) SourceFeedGap(newRefs.last(), nextPageKey) else null
    val items = newRefs + existing
    val updated = copy(
        items = items,
        legacyMangaIds = emptyList(),
        gaps = listOfNotNull(gap) + gaps,
        newItems = newItems.afterArrivalAbove(existing.first(), items),
    )
    return TimelineUpdate(updated, addedCount = newRefs.size, gap = gap)
}

/**
 * A page loaded into [gap]. Its items go below the gap's item until one of them is already further down, which closes
 * the gap; so does the end of the listing.
 */
internal fun SourceFeedTimeline.withGapPage(
    gap: SourceFeedGap,
    pageRefs: List<FeedItemRef>,
    nextPageKey: Long?,
): TimelineUpdate {
    val existing = resolvedItems()
    val gapIndex = existing.indexOf(gap.after)
    if (gapIndex < 0 || gap !in gaps) return TimelineUpdate(withoutGap(gap), addedCount = 0, gap = null)

    val below = existing.subList(gapIndex + 1, existing.size).toHashSet()
    val overlapIndex = pageRefs.indexOfFirst { it in below }
    val existingSet = existing.toHashSet()
    val newRefs = (if (overlapIndex >= 0) pageRefs.take(overlapIndex) else pageRefs)
        .filterNot { it in existingSet }
        .distinct()
    val remaining = if (overlapIndex >= 0 || nextPageKey == null) {
        null
    } else {
        SourceFeedGap(newRefs.lastOrNull() ?: gap.after, nextPageKey)
    }

    val updated = copy(
        items = existing.take(gapIndex + 1) + newRefs + existing.drop(gapIndex + 1),
        legacyMangaIds = emptyList(),
        gaps = gaps.mapNotNull { if (it == gap) remaining else it },
    )
    return TimelineUpdate(updated, addedCount = newRefs.size, gap = remaining)
}

internal fun SourceFeedTimeline.withoutGap(gap: SourceFeedGap): SourceFeedTimeline {
    return copy(gaps = gaps - gap)
}

/**
 * The reader reached the newest item, which the next new items then start above. Only when that shows them some of the
 * new items: a line synced from another device can sit on this one's newest item, with the items above it not loaded
 * here yet, and marking those viewed would move the line past them on the device that has them.
 */
internal fun SourceFeedTimeline.withNewItemsViewed(): SourceFeedTimeline {
    val newItems = newItems?.takeUnless { it.viewed } ?: return this
    val items = resolvedItems()
    if (items.indexOf(newItems.firstSeen) <= 0) return this
    return copy(newItems = newItems.copy(viewed = true, seenThrough = items.first()))
}

/**
 * The line, still unviewed from before a refresh, once that refresh brought items above [previousTop] and caught up with
 * it. A line above [previousTop] would show those new items as seen, so it moves down to [previousTop]. That happens
 * with a line from another device: a listing that moves an item up when it changes, as a latest-updates one does, can
 * put the line's item at a different place here, or among this refresh's items, or nowhere here. Never up: where this
 * device can't tell, items count as new rather than seen. While a gap above [previousTop] is left, the line waits.
 */
internal fun SourceFeedTimeline.withLineSettledAt(previousTop: FeedItemRef): SourceFeedTimeline {
    val line = newItems?.takeUnless { it.viewed } ?: return this
    val items = resolvedItems()
    val topIndex = items.indexOf(previousTop)
    if (topIndex < 0 || gaps.any { items.indexOf(it.after) in 0..<topIndex }) return this
    if (items.indexOf(line.firstSeen) >= topIndex) return this
    return copy(newItems = line.copy(firstSeen = previousTop))
}

/**
 * The timeline with only [kept] of its items, in their order. A gap whose item is dropped moves up to the nearest
 * remaining item above it, and the new-items boundary moves down to the nearest remaining item below it.
 */
internal fun SourceFeedTimeline.retainingItems(kept: List<FeedItemRef>): SourceFeedTimeline {
    val existing = resolvedItems()
    val keptSet = kept.toHashSet()
    val gaps = gaps
        .mapNotNull { gap ->
            val index = existing.indexOf(gap.after)
            if (index < 0) return@mapNotNull null
            existing.subList(0, index + 1).lastOrNull { it in keptSet }?.let { gap.copy(after = it) }
        }
        .distinctBy { it.after }
    val newItems = newItems?.let { marker ->
        val index = existing.indexOf(marker.firstSeen)
        if (index < 0) return@let null
        existing.drop(index).firstOrNull { it in keptSet }?.let { marker.copy(firstSeen = it) }
    }
    return copy(items = kept, legacyMangaIds = emptyList(), gaps = gaps, newItems = newItems)
}

/**
 * The line once items arrived above [previousTop], [items] holding them all. A batch the reader has viewed gives way
 * to a new one, starting at the newest item they reached on any device, when that is among [items]: another device may
 * have shown the reader more, or less, than this one had loaded.
 */
private fun SourceFeedNewItems?.afterArrivalAbove(
    previousTop: FeedItemRef,
    items: List<FeedItemRef>,
): SourceFeedNewItems {
    if (this != null && !viewed) return this
    val seenThrough = this?.seenThrough?.takeIf { it in items }
    return SourceFeedNewItems(firstSeen = seenThrough ?: previousTop)
}
