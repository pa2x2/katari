package eu.kanade.tachiyomi.ui.browse.feed.timeline

import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.SourceFeedTimeline

/*
 * How pages of a feed its source pages itself join the timeline. The source says where a page belongs: items newer
 * than the timeline's newest go right above it, older ones right below its oldest. An item the timeline holds already
 * stays where it is.
 */

/** A page of the items directly newer than the timeline's newest. */
internal fun SourceFeedTimeline.withNewerItems(pageRefs: List<FeedItemRef>): TimelineUpdate {
    val existing = resolvedItems()
    val held = existing.toHashSet()
    val added = pageRefs.filterNot(held::contains).distinct()
    if (added.isEmpty()) return TimelineUpdate(this)
    val updated = copy(
        items = added + existing,
        legacyMangaIds = emptyList(),
        newItems = existing.firstOrNull()
            ?.let { previousTop -> newItems.afterArrivalAbove(previousTop, startsAt = added + existing) }
            ?: newItems,
    )
    return TimelineUpdate(updated, added = added)
}

/** A page of the items directly older than the timeline's oldest; [nextPageKey] is null when the feed ends there. */
internal fun SourceFeedTimeline.withOlderItems(pageRefs: List<FeedItemRef>, nextPageKey: Long?): TimelineUpdate {
    val existing = resolvedItems()
    val held = existing.toHashSet()
    val added = pageRefs.filterNot(held::contains).distinct()
    val updated = copy(items = existing + added, legacyMangaIds = emptyList(), nextPageKey = nextPageKey)
    return TimelineUpdate(updated, added = added)
}
