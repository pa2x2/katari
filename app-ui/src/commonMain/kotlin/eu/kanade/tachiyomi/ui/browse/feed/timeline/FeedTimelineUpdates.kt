package eu.kanade.tachiyomi.ui.browse.feed.timeline

import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.SourceFeedGap
import eu.kanade.domain.source.model.SourceFeedNewItems
import eu.kanade.domain.source.model.SourceFeedTimeline

/*
 * How pages of a chronological listing join a saved timeline. The listing is newest first, and new uploads push
 * everything down while a feed catches up, so a page loaded later can repeat items an earlier page already brought; those
 * are skipped, never added twice. A listing that moves an item up when it changes, as a latest-updates one does, lists it
 * above items that are new since the timeline last caught up; it moves up to its new place and counts as new.
 *
 * So the timeline resumes in a page not at the first item it already has, but where the page starts following its own
 * order: its items in the same order, some perhaps gone from the listing, with items it lacks only where it is open,
 * right below an item with a gap or below its last item.
 */

internal data class TimelineUpdate(
    val timeline: SourceFeedTimeline,
    /** The items this page put above where they were: new ones and ones the listing moved up, newest first. */
    val added: List<FeedItemRef> = emptyList(),
    /** The gap left open after this page, or null when there is nothing more to load into it. */
    val gap: SourceFeedGap? = null,
)

internal fun TimelineUpdate.refreshedAt(at: Long): TimelineUpdate = copy(timeline = timeline.copy(refreshedAt = at))

/**
 * The first page of a refresh. Its items above where the timeline resumes go above the timeline; when it doesn't
 * resume on this page, the rest of the listing down to the timeline is still missing, so a gap opens below them.
 */
internal fun SourceFeedTimeline.withRefreshPage(pageRefs: List<FeedItemRef>, nextPageKey: Long?): TimelineUpdate {
    val existing = resolvedItems()
    if (existing.isEmpty()) return TimelineUpdate(SourceFeedTimeline.fromItems(pageRefs.distinct(), nextPageKey))

    val resumeIndex = resumeIndex(pageRefs, below = -1)
    val added = pageRefs.take(resumeIndex ?: pageRefs.size).distinct()
    if (added.isEmpty()) return TimelineUpdate(this)

    val existingSet = existing.toHashSet()
    val stayed = retainingItems(existing - added.toHashSet())
    val gap = if (resumeIndex == null && nextPageKey != null) SourceFeedGap(added.last(), nextPageKey) else null
    val updated = stayed.copy(
        items = added + stayed.items,
        legacyMangaIds = emptyList(),
        gaps = listOfNotNull(gap) + stayed.gaps,
        newItems = stayed.items.firstOrNull()
            ?.let { stayedTop ->
                stayed.newItems.afterArrivalAbove(
                    stayedTop,
                    startsAt =
                    added.filterNot(existingSet::contains) + stayed.items,
                )
            }
            ?: stayed.newItems,
    )
    return TimelineUpdate(updated, added = added, gap = gap)
}

/**
 * A page loaded into [gap]. Its items go below the gap's item until the timeline below the gap resumes, which closes
 * the gap; so does the end of the listing.
 */
internal fun SourceFeedTimeline.withGapPage(
    gap: SourceFeedGap,
    pageRefs: List<FeedItemRef>,
    nextPageKey: Long?,
): TimelineUpdate {
    val existing = resolvedItems()
    val gapIndex = existing.indexOf(gap.after)
    if (gapIndex < 0 || gap !in gaps) return TimelineUpdate(withoutGap(gap))

    val resumeIndex = resumeIndex(pageRefs, below = gapIndex)
    val above = existing.subList(0, gapIndex + 1).toHashSet()
    val added = pageRefs.take(resumeIndex ?: pageRefs.size).filterNot { it in above }.distinct()
    val remaining = if (resumeIndex != null || nextPageKey == null) {
        null
    } else {
        SourceFeedGap(added.lastOrNull() ?: gap.after, nextPageKey)
    }

    val stayed = retainingItems(existing - added.toHashSet())
    val updated = stayed.copy(
        items = stayed.items.take(gapIndex + 1) + added + stayed.items.drop(gapIndex + 1),
        legacyMangaIds = emptyList(),
        gaps = stayed.gaps.mapNotNull { if (it == gap) remaining else it },
    )
    return TimelineUpdate(updated, added = added, gap = remaining)
}

/**
 * Where the timeline below its item at [below] resumes in [pageRefs], or null when it doesn't on this page. An item it
 * has with nothing following, as at the end of a page, counts: it might have moved up, but nothing on the page says so.
 */
private fun SourceFeedTimeline.resumeIndex(pageRefs: List<FeedItemRef>, below: Int): Int? {
    val existing = resolvedItems()
    val indices = existing.withIndex().associate { (index, ref) -> ref to index }
    val openBelow = gaps.mapNotNullTo(hashSetOf(existing.lastIndex)) { indices[it.after] }

    fun followsTimeline(start: Int): Boolean {
        var previous = indices[pageRefs[start]]?.takeIf { it > below } ?: return false
        for (ref in pageRefs.subList(start + 1, pageRefs.size)) {
            val index = indices[ref]
            when {
                index == null -> if (previous !in openBelow) return false
                index <= previous -> return false
                else -> previous = index
            }
        }
        return true
    }

    return pageRefs.indices.firstOrNull(::followsTimeline)
}

/**
 * The item that arrivals not on screen yet wait right above, once [update] changed this timeline: the first item that
 * stayed where it was. [waitingAbove] is that item before the update, null when nothing waited; it gives way to the next
 * one when the update moves it up among the arrivals or drops it.
 */
internal fun SourceFeedTimeline.arrivalsWaitAbove(waitingAbove: FeedItemRef?, update: TimelineUpdate): FeedItemRef? {
    val existing = resolvedItems()
    val updated = update.timeline.resolvedItems()
    val arrivedOnTop = update.added.isNotEmpty() && update.added.first() == updated.first()
    if (waitingAbove == null && !arrivedOnTop) return null
    val stayed = updated.toHashSet() - update.added.toHashSet()
    return existing.drop(existing.indexOf(waitingAbove).coerceAtLeast(0)).firstOrNull { it in stayed }
}

internal fun SourceFeedTimeline.withoutGap(gap: SourceFeedGap): SourceFeedTimeline {
    return copy(gaps = gaps - gap)
}

/**
 * The reader reached [newest], which the next new items then start above. Not when items have arrived above it since the
 * screen last drew the feed, as the reader hasn't seen those. And only when reaching it shows them some of the
 * new items: a line synced from another device can sit on this one's newest item, with the items above it not loaded
 * here yet, and marking those viewed would move the line past them on the device that has them.
 */
internal fun SourceFeedTimeline.withNewItemsViewed(newest: FeedItemRef): SourceFeedTimeline {
    val newItems = newItems?.takeUnless { it.viewed } ?: return this
    val items = resolvedItems()
    if (items.firstOrNull() != newest || items.indexOf(newItems.firstSeen) <= 0) return this
    return copy(newItems = newItems.copy(viewed = true, seenThrough = newest))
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
 * remaining item above it, and the new-items boundary moves down to the nearest remaining item below it. A boundary on
 * an item not loaded here, as one synced from another device can be, stays.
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
        if (index < 0) return@let marker
        existing.drop(index).firstOrNull { it in keptSet }?.let { marker.copy(firstSeen = it) }
    }
    return copy(items = kept, legacyMangaIds = emptyList(), gaps = gaps, newItems = newItems)
}

/**
 * The line once items arrived above [previousTop]. A batch the reader has viewed gives way to a new one, starting at the
 * newest item they reached on any device when that is among [startsAt]: another device may have shown the reader more,
 * or less, than this one had loaded. An item that moved up is left out, as the reader may have reached it before.
 */
internal fun SourceFeedNewItems?.afterArrivalAbove(
    previousTop: FeedItemRef,
    startsAt: List<FeedItemRef>,
): SourceFeedNewItems {
    if (this != null && !viewed) return this
    val seenThrough = this?.seenThrough?.takeIf { it in startsAt }
    return SourceFeedNewItems(firstSeen = seenThrough ?: previousTop)
}
