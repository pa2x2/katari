package eu.kanade.tachiyomi.ui.browse.feed.timeline

import androidx.paging.PagingSource
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.FilterStateNode
import eu.kanade.domain.source.model.SourceFeedGap
import eu.kanade.domain.source.model.SourceFeedTimeline
import eu.kanade.domain.source.model.snapshot
import eu.kanade.domain.source.service.BrowseFeedService
import eu.kanade.tachiyomi.source.entry.EntryFilterList
import eu.kanade.tachiyomi.source.entry.filter.requireValidFilters
import eu.kanade.tachiyomi.ui.browse.feed.FeedViewModel
import kotlinx.coroutines.CancellationException

/** A listing a feed is made from: one of its source's catalogue listings, paged by page number. */
interface FeedListing<T : Any> {
    suspend fun resolveFilters(): EntryFilterList

    fun createPagingSource(filters: EntryFilterList): PagingSource<Long, T>

    /** Whether a page failed with [error] only because the listing has no items past it. */
    fun isEndOfListing(error: Throwable): Boolean
}

/**
 * The pages of a feed made from a catalogue listing. Nothing says where a page joins the timeline, so a refresh joins
 * by the items it shares with it ([withRefreshPage]) and leaves a gap where it can't catch up within
 * [CATCH_UP_PAGE_LIMIT] pages. A feed that isn't [chronological] is loaded again from its first page instead.
 */
internal class ListingFeedPages<T : Any>(
    private val feedId: String,
    private val initialFilterSnapshot: List<FilterStateNode>,
    private val chronological: Boolean,
    private val browseFeedService: BrowseFeedService,
    private val listing: FeedListing<T>,
) : FeedPages<T> {

    private var resolvedFilters: EntryFilterList? = null

    override suspend fun refresh(timeline: FeedTimelineEditor<T>): List<FeedItemRef> {
        if (!chronological) return refreshCurrentPage(timeline)

        val pagingSource = newPagingSource()
        val page = loadPage(pagingSource, null)
        val pageRefs = timeline.accept(page.data)
        val refreshedAt = System.currentTimeMillis()
        val result = timeline.edit({ it.withRefreshPage(pageRefs, page.nextKey).refreshedAt(refreshedAt) }) {
                refreshed,
                _,
            ->
            refreshed.copy(isRefreshing = false, hasLoaded = true)
        }
        val gapAdded = result.gap?.let { fillGap(timeline, it, pagesLoaded = 1, pagingSource = pagingSource) }
        return result.added + gapAdded.orEmpty()
    }

    override suspend fun fillGap(
        timeline: FeedTimelineEditor<T>,
        gap: SourceFeedGap,
        pagesLoaded: Int,
    ): List<FeedItemRef> = fillGap(timeline, gap, pagesLoaded, pagingSource = null)

    /** Loads [gap] page by page until it closes or [CATCH_UP_PAGE_LIMIT] pages have been read for it. */
    private suspend fun fillGap(
        timeline: FeedTimelineEditor<T>,
        gap: SourceFeedGap,
        pagesLoaded: Int,
        pagingSource: PagingSource<Long, T>?,
    ): List<FeedItemRef> {
        val added = mutableListOf<FeedItemRef>()
        var current = gap
        var loaded = pagesLoaded
        timeline.update { it.copy(gapLoad = FeedViewModel.GapLoad(current.after, loaded), gapError = null) }

        try {
            val gapSource = pagingSource ?: newPagingSource()
            while (loaded < CATCH_UP_PAGE_LIMIT) {
                val page = try {
                    loadPage(gapSource, current.nextPageKey)
                } catch (e: Throwable) {
                    if (e is CancellationException) throw e
                    if (listing.isEndOfListing(e)) {
                        val closed = current
                        timeline.edit({ TimelineUpdate(it.withoutGap(closed)) })
                    } else {
                        timeline.update { it.copy(gapError = FeedViewModel.GapError(current, e)) }
                    }
                    return added
                }

                loaded++
                val pageRefs = timeline.accept(page.data)
                val loading = current
                val pagesSoFar = loaded
                val result = timeline.edit({ it.withGapPage(loading, pageRefs, page.nextKey) }) { loadedState, update ->
                    loadedState.copy(gapLoad = update.gap?.let { FeedViewModel.GapLoad(it.after, pagesSoFar) })
                }
                added += result.added
                current = result.gap ?: return added
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            timeline.update { it.copy(gapError = FeedViewModel.GapError(current, e)) }
        } finally {
            timeline.update { it.copy(gapLoad = null) }
        }
        return added
    }

    private suspend fun refreshCurrentPage(timeline: FeedTimelineEditor<T>): List<FeedItemRef> {
        val page = loadPage(newPagingSource(), null)
        val refs = timeline.accept(page.data)
        val previous = timeline.state.itemRefs.toHashSet()
        val refreshed = SourceFeedTimeline.fromItems(refs, page.nextKey, refreshedAt = System.currentTimeMillis())
        timeline.edit({ TimelineUpdate(refreshed) })
        return refs.filterNot(previous::contains)
    }

    /** Scans up to [MAX_APPEND_PAGE_SCANS] pages for items the feed doesn't have yet. */
    override suspend fun append(timeline: FeedTimelineEditor<T>) {
        var pageKey = timeline.state.nextPageKey ?: return
        val knownRefs = timeline.state.itemRefs.toHashSet()
        val newRefs = mutableListOf<FeedItemRef>()
        var nextPageKey: Long? = pageKey
        var error: Throwable? = null
        var pagesScanned = 0

        timeline.update { it.copy(isAppending = true, appendError = null) }

        try {
            val pagingSource = newPagingSource()
            while (pagesScanned < MAX_APPEND_PAGE_SCANS) {
                val page = try {
                    loadPage(pagingSource, pageKey)
                } catch (e: Throwable) {
                    if (e is CancellationException) throw e
                    if (listing.isEndOfListing(e)) nextPageKey = null else error = e
                    break
                }

                pagesScanned++
                newRefs += timeline.accept(page.data).filter(knownRefs::add)
                nextPageKey = page.nextKey
                if (newRefs.isNotEmpty()) break
                pageKey = page.nextKey ?: break
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            error = e
        }

        val appendedNextPageKey = if (error != null) timeline.state.nextPageKey else nextPageKey
        timeline.edit({ current ->
            val existing = current.resolvedItems()
            val existingSet = existing.toHashSet()
            val appended = current.copy(
                items = existing + newRefs.filterNot { it in existingSet },
                legacyMangaIds = emptyList(),
                nextPageKey = appendedNextPageKey,
            )
            TimelineUpdate(appended)
        }) { appendedState, _ ->
            appendedState.copy(isAppending = false, hasLoaded = true, appendError = error)
        }
    }

    private suspend fun newPagingSource(): PagingSource<Long, T> {
        return listing.createPagingSource(ensureFiltersLoaded())
    }

    private suspend fun loadPage(
        pagingSource: PagingSource<Long, T>,
        pageKey: Long?,
    ): PagingSource.LoadResult.Page<Long, T> {
        val params: PagingSource.LoadParams<Long> = if (pageKey == null) {
            PagingSource.LoadParams.Refresh(
                key = null,
                loadSize = PAGE_SIZE,
                placeholdersEnabled = false,
            )
        } else {
            PagingSource.LoadParams.Append(
                key = pageKey,
                loadSize = PAGE_SIZE,
                placeholdersEnabled = false,
            )
        }

        return when (val result = pagingSource.load(params)) {
            is PagingSource.LoadResult.Page -> result
            is PagingSource.LoadResult.Error -> throw result.throwable
            is PagingSource.LoadResult.Invalid -> error("Invalid paging state for feed $feedId")
        }
    }

    private suspend fun ensureFiltersLoaded(): EntryFilterList {
        resolvedFilters?.let { return it }
        val filters = listing.resolveFilters()
        filters.requireValidFilters()
        val presetId = browseFeedService.feedsSnapshot().firstOrNull { it.id == feedId }?.presetId
        val original = browseFeedService.presetsSnapshot().firstOrNull { it.id == presetId }
        if (original != null && original.filters == initialFilterSnapshot) {
            browseFeedService.migratePresetFilters(original, filters.snapshot())
        }
        resolvedFilters = filters
        return filters
    }

    companion object {
        /** Pages one refresh or one tap on a gap loads before it leaves the rest as a gap. */
        const val CATCH_UP_PAGE_LIMIT = 10

        private const val PAGE_SIZE = 25
        private const val MAX_APPEND_PAGE_SCANS = 10
    }
}

private fun TimelineUpdate.refreshedAt(at: Long): TimelineUpdate = copy(timeline = timeline.copy(refreshedAt = at))
