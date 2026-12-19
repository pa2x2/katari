package eu.kanade.tachiyomi.ui.browse.feed.timeline

import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.SourceFeedGap
import eu.kanade.domain.source.model.SourceFeedTimeline
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedAnchor
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedAnchorLostException
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedDirection
import kotlinx.coroutines.CancellationException

/**
 * A page of a feed its source pages itself, newest item first, with the items the next pages continue from. Those
 * stay when the feed hides the page's items, so paging goes on past them.
 */
class SourceFeedPage<T : Any>(
    val items: List<T>,
    val hasMore: Boolean,
    val newest: EntryFeedAnchor?,
    val oldest: EntryFeedAnchor?,
)

/**
 * The pages of a feed its source pages itself. A refresh asks for the items directly newer than the newest one the
 * timeline holds until the source has no more, and scrolling down asks for those directly older than the oldest, so
 * the timeline never has a gap. When the source has lost the item a request continues from, the next item the timeline
 * holds is tried, up to [MAX_ANCHOR_TRIES] of them; past those, a refresh starts the timeline over from the newest items
 * and scrolling down ends.
 */
internal class SourceFeedPages<T : Any>(
    private val load: suspend (EntryFeedDirection, EntryFeedAnchor?) -> SourceFeedPage<T>,
    private val clock: () -> Long = System::currentTimeMillis,
) : FeedPages<T> {

    // Where the last page scrolling down loaded ends, which may be below the timeline's oldest item when the feed hid
    // the items there; null until this model loads one.
    private var olderFrom: EntryFeedAnchor? = null

    override suspend fun refresh(timeline: FeedTimelineEditor<T>): List<FeedItemRef> {
        var page = loadNextTo(timeline.state.itemRefs, EntryFeedDirection.NEWER) ?: return startOver(timeline)
        var anchor: EntryFeedAnchor? = null
        val added = mutableListOf<FeedItemRef>()
        while (true) {
            val pageRefs = timeline.accept(page.items)
            val refreshedAt = clock()
            val result = timeline.edit({ it.withNewerItems(pageRefs).refreshedAt(refreshedAt) })
            added.addAll(0, result.added)
            val newest = page.newest
            // A source that answers the same page again would keep the refresh going forever
            if (!page.hasMore || newest == null || newest == anchor) return added
            anchor = newest
            page = load(EntryFeedDirection.NEWER, newest)
        }
    }

    /** Loads the newest items as the whole timeline, for a feed that has none or can't be continued. */
    private suspend fun startOver(timeline: FeedTimelineEditor<T>): List<FeedItemRef> {
        val previous = timeline.state.itemRefs.toHashSet()
        val page = load(EntryFeedDirection.NEWEST, null)
        val refs = timeline.accept(page.items).distinct()
        olderFrom = page.oldest
        val started = SourceFeedTimeline.fromItems(
            items = refs,
            nextPageKey = if (page.hasMore && page.oldest != null) FIRST_PAGE + 1 else null,
            refreshedAt = clock(),
        )
        timeline.edit({ TimelineUpdate(started) })
        return refs.filterNot(previous::contains)
    }

    override suspend fun append(timeline: FeedTimelineEditor<T>) {
        val pageKey = timeline.state.nextPageKey ?: return
        var nextPageKey: Long? = pageKey
        var error: Throwable? = null
        timeline.update { it.copy(isAppending = true, appendError = null) }
        try {
            var scans = 0
            while (scans < MAX_APPEND_PAGE_SCANS) {
                val page = loadOlder(timeline.state.itemRefs)
                if (page == null) {
                    nextPageKey = null
                    break
                }
                scans++
                olderFrom = page.oldest
                nextPageKey = if (page.hasMore && page.oldest != null) pageKey + scans else null
                val pageRefs = timeline.accept(page.items)
                val pageNextKey = nextPageKey
                val result = timeline.edit({ it.withOlderItems(pageRefs, pageNextKey) })
                if (result.added.isNotEmpty() || pageNextKey == null) break
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            error = e
        }
        timeline.update { it.copy(isAppending = false, hasLoaded = true, appendError = error) }
    }

    private suspend fun loadOlder(refs: List<FeedItemRef>): SourceFeedPage<T>? {
        olderFrom?.let { from ->
            try {
                return load(EntryFeedDirection.OLDER, from)
            } catch (_: EntryFeedAnchorLostException) {
                olderFrom = null
            }
        }
        return loadNextTo(refs.asReversed(), EntryFeedDirection.OLDER)
    }

    /** The page next to the first item of [refs] the source still has, or null when it has none of the first few. */
    private suspend fun loadNextTo(refs: List<FeedItemRef>, direction: EntryFeedDirection): SourceFeedPage<T>? {
        val anchors = refs.asSequence()
            .mapNotNull { ref -> ref.key?.let { key -> ref.cursor?.let { cursor -> EntryFeedAnchor(key, cursor) } } }
            .take(MAX_ANCHOR_TRIES)
        for (anchor in anchors) {
            try {
                return load(direction, anchor)
            } catch (_: EntryFeedAnchorLostException) {
                continue
            }
        }
        return null
    }

    override suspend fun fillGap(
        timeline: FeedTimelineEditor<T>,
        gap: SourceFeedGap,
        pagesLoaded: Int,
    ): List<FeedItemRef> {
        // The source places every page, so its feeds leave no gaps to fill
        timeline.edit({ TimelineUpdate(it.withoutGap(gap)) })
        return emptyList()
    }

    companion object {
        /** Items the timeline holds that a request tries to continue from before it gives up on the timeline. */
        const val MAX_ANCHOR_TRIES = 5

        private const val FIRST_PAGE = 1L

        // Pages of hidden items scrolling down reads through before it waits for the next scroll
        private const val MAX_APPEND_PAGE_SCANS = 10
    }
}
