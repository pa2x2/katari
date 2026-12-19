package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingSource
import eu.kanade.domain.source.feed.FeedItemKey
import eu.kanade.domain.source.feed.SourceFeedState
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.SourceFeedAnchor
import eu.kanade.domain.source.model.SourceFeedGap
import eu.kanade.domain.source.model.SourceFeedNewItems
import eu.kanade.domain.source.model.SourceFeedTimeline
import eu.kanade.domain.source.model.snapshot
import eu.kanade.domain.source.service.BrowseFeedService
import eu.kanade.tachiyomi.source.entry.EntryFilterList
import eu.kanade.tachiyomi.source.entry.filter.requireValidFilters
import eu.kanade.tachiyomi.ui.base.observation.ObservedItemStore
import eu.kanade.tachiyomi.ui.browse.feed.timeline.TimelineUpdate
import eu.kanade.tachiyomi.ui.browse.feed.timeline.retainingItems
import eu.kanade.tachiyomi.ui.browse.feed.timeline.withGapPage
import eu.kanade.tachiyomi.ui.browse.feed.timeline.withLineSettledAt
import eu.kanade.tachiyomi.ui.browse.feed.timeline.withNewItemsViewed
import eu.kanade.tachiyomi.ui.browse.feed.timeline.withRefreshPage
import eu.kanade.tachiyomi.ui.browse.feed.timeline.withoutGap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class FeedViewModel<T : Any>(
    private val feedId: String,
    private val initialFilterSnapshot: List<eu.kanade.domain.source.model.FilterStateNode>,
    private val chronological: Boolean = true,
    private val browseFeedService: BrowseFeedService,
    private val hideInLibraryItems: Boolean,
    private val source: FeedItemSource<T>,
    /** The tab's use, which holds back positions other devices move to while the person is using the feeds. */
    private val use: FeedUse,
    private val workerDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    val state: StateFlow<FeedViewModel.State>
        field = MutableStateFlow<FeedViewModel.State>(State())

    private val _events = Channel<Event>(Channel.UNLIMITED)
    val events: Flow<Event> = _events.receiveAsFlow()

    @Volatile
    private var currentSavedAnchor = SourceFeedAnchor()
    private var resolvedFilters: EntryFilterList? = null

    // Refreshes, appends and gap loads page the same source and edit the same timeline, so only one runs at a time.
    private val loadLock = Mutex()
    private val persistLock = Mutex()

    // The last timeline this model saved, so the saved-timeline flow only applies changes made elsewhere.
    @Volatile
    private var lastPersistedTimeline: SourceFeedTimeline? = null

    // Positions are written one at a time, the latest first when the reader scrolls faster than they are written. A
    // channel, not a state: going back to the place saved last, after another device moved the feed, is written again.
    private val positionWrites = Channel<SourceFeedAnchor>(Channel.CONFLATED)

    private val positionElsewhere = FeedPositionElsewhere(
        scope = viewModelScope + workerDispatcher,
        use = use,
        reach = { key, index -> loadLock.withLock { loadUntilReached(key, index) } },
        moveTo = ::moveToPlaceElsewhere,
        notFound = { _events.trySend(Event.PlaceElsewhereNotFound) },
        missed = { browseFeedService.markPositionMissed(feedId, it) },
    )

    private val itemStore = ObservedItemStore(
        scope = viewModelScope + workerDispatcher,
        keyOf = source::itemRef,
        observeItems = source::observeItems,
    )

    init {
        viewModelScope.launch(workerDispatcher) {
            val stored = browseFeedService.feedStateSnapshot(feedId)
            val timeline = browseFeedService.timelineSnapshot(feedId).copy(newItems = stored.newItems)
            currentSavedAnchor = SourceFeedAnchor.fromItem(stored.position?.ref, stored.scrollOffset)
            lastPersistedTimeline = timeline
            state.update {
                it.withTimeline(timeline).copy(
                    savedAnchor = currentSavedAnchor,
                    hasLoaded = timeline.resolvedItems().isNotEmpty(),
                    stateLoaded = true,
                )
            }
            val followsElsewhere = positionElsewhere.opened(stored, timeline.resolvedItems())

            launch {
                browseFeedService.timeline(feedId).collectLatest { saved ->
                    if (saved == lastPersistedTimeline?.copy(newItems = null)) return@collectLatest
                    state.update {
                        it.withTimeline(saved.copy(newItems = it.newItems))
                            .copy(hasLoaded = it.hasLoaded || saved.resolvedItems().isNotEmpty())
                    }
                }
            }
            launch {
                browseFeedService.feedState(feedId).collect(::onStoredState)
            }
            launch {
                positionWrites.receiveAsFlow().collect { anchor ->
                    val item = anchor.resolvedItem()
                    val index = state.value.itemRefs.indexOf(item).takeIf { it >= 0 }
                    browseFeedService.savePosition(feedId, item, index, anchor.scrollOffset)
                }
            }

            if (!followsElsewhere) {
                launchLoad {
                    if (hideInLibraryItems) {
                        normalizeTimeline()
                    }

                    // A chronological feed keeps the reader's place while new items arrive above it; any other feed
                    // would lose it, so only an empty one loads unasked.
                    if (chronological || state.value.itemRefs.isEmpty()) {
                        refreshInternal(reportsNothingNew = false)
                    }
                }
            }
        }
    }

    fun refresh() {
        launchLoad { refreshInternal(reportsNothingNew = true) }
    }

    fun loadMore() {
        if (state.value.nextPageKey == null) return
        launchLoad { appendInternal() }
    }

    fun loadGap(gap: SourceFeedGap) {
        launchLoad { loadGapInternal(gap, pagesLoaded = 0, pagingSource = null) }
    }

    fun saveAnchor(itemRef: FeedItemRef?, scrollOffset: Int) {
        val anchor = SourceFeedAnchor.fromItem(itemRef, scrollOffset)

        if (currentSavedAnchor == anchor) return

        currentSavedAnchor = anchor

        if (positionElsewhere.readerMoved()) savePosition(anchor)
    }

    /** The reader's feed is now at [request]'s item. */
    fun positionShown(request: PositionRequest) {
        state.update { if (it.positionRequest == request) it.copy(positionRequest = null) else it }
    }

    fun savedAnchorSnapshot(): SourceFeedAnchor {
        return currentSavedAnchor
    }

    /** The reader has scrolled up to the newest item; the next refresh that brings items starts a new batch. */
    fun markNewItemsViewed() {
        if (state.value.newItems?.viewed != false) return
        viewModelScope.launch(workerDispatcher) {
            editTimeline({ TimelineUpdate(it.withNewItemsViewed()) })
        }
    }

    fun itemState(ref: FeedItemRef): StateFlow<T?> {
        return itemStore.stateOf(ref)
    }

    private fun launchLoad(block: suspend () -> Unit) {
        if (!loadLock.tryLock()) return
        viewModelScope.launch(workerDispatcher) {
            try {
                block()
            } finally {
                loadLock.unlock()
            }
        }
    }

    /** Loads the feed's first page; [reportsNothingNew] says so with [Event.NoNewItems] when it brought nothing new. */
    private suspend fun refreshInternal(reportsNothingNew: Boolean) {
        if (!chronological) {
            refreshCurrentPageInternal(reportsNothingNew)
            return
        }

        state.update { it.copy(isRefreshing = true, error = null) }

        val (pagingSource, page) = try {
            val pagingSource = newPagingSource()
            pagingSource to loadPage(pagingSource, null)
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            state.update { it.copy(isRefreshing = false, hasLoaded = true, error = e) }
            return
        }

        val pageRefs = acceptVisibleItems(page.data)
        val previousItems = state.value.itemRefs
        val lineCarried = state.value.newItems?.viewed == false
        val refreshedAt = System.currentTimeMillis()
        val result = editTimeline({ it.withRefreshPage(pageRefs, page.nextKey).refreshedAt(refreshedAt) }) {
                refreshed,
                _,
            ->
            refreshed.copy(isRefreshing = false, hasLoaded = true)
        }

        val gapAdded = result.gap?.let { loadGapInternal(it, pagesLoaded = 1, pagingSource = pagingSource) }.orEmpty()
        val added = (result.added + gapAdded).toHashSet()
        // Items that moved up count as new, so the line settles no higher than the first item that stayed where it was
        val previousTop = previousItems.firstOrNull { it !in added }
        if (previousTop != null && lineCarried && added.isNotEmpty()) {
            editTimeline({ TimelineUpdate(it.withLineSettledAt(previousTop)) })
        }
        if (reportsNothingNew && previousItems.isNotEmpty() && result.added.isEmpty()) _events.send(Event.NoNewItems)
    }

    /**
     * Loads [gap] page by page until it closes or [CATCH_UP_PAGE_LIMIT] pages, counting [pagesLoaded] already loaded
     * for it, have been read. What is left stays a gap the reader can load later. Returns the items the pages added.
     */
    @IgnorableReturnValue
    private suspend fun loadGapInternal(
        gap: SourceFeedGap,
        pagesLoaded: Int,
        pagingSource: PagingSource<Long, T>?,
    ): List<FeedItemRef> {
        val added = mutableListOf<FeedItemRef>()
        var current = gap
        var loaded = pagesLoaded
        state.update { it.copy(gapLoad = GapLoad(current.after, loaded), gapError = null) }

        try {
            val gapSource = pagingSource ?: newPagingSource()
            while (loaded < CATCH_UP_PAGE_LIMIT) {
                val page = try {
                    loadPage(gapSource, current.nextPageKey)
                } catch (e: Throwable) {
                    if (e is CancellationException) throw e
                    if (source.isEndOfListing(e)) {
                        val closed = current
                        editTimeline({ TimelineUpdate(it.withoutGap(closed)) })
                    } else {
                        state.update { it.copy(gapError = GapError(current, e)) }
                    }
                    return added
                }

                loaded++
                val pageRefs = acceptVisibleItems(page.data)
                val loading = current
                val pagesSoFar = loaded
                val result = editTimeline({ it.withGapPage(loading, pageRefs, page.nextKey) }) { loadedState, update ->
                    loadedState.copy(gapLoad = update.gap?.let { GapLoad(it.after, pagesSoFar) })
                }
                added += result.added
                current = result.gap ?: return added
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            state.update { it.copy(gapError = GapError(current, e)) }
        } finally {
            state.update { it.copy(gapLoad = null) }
        }
        return added
    }

    private suspend fun refreshCurrentPageInternal(reportsNothingNew: Boolean) {
        state.update { it.copy(isRefreshing = true, error = null) }

        val page = try {
            loadPage(newPagingSource(), null)
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            state.update { it.copy(isRefreshing = false, hasLoaded = true, error = e) }
            return
        }

        val refs = acceptVisibleItems(page.data)
        val previous = state.value.itemRefs.toHashSet()
        val refreshed = SourceFeedTimeline.fromItems(refs, page.nextKey, refreshedAt = System.currentTimeMillis())
        editTimeline({ TimelineUpdate(refreshed) }) { refreshedState, _ ->
            refreshedState.copy(isRefreshing = false, hasLoaded = true)
        }
        if (reportsNothingNew && previous.isNotEmpty() && refs.all { it in previous }) _events.send(Event.NoNewItems)
    }

    private suspend fun appendInternal() {
        var pageKey = state.value.nextPageKey ?: return
        val knownRefs = state.value.itemRefs.toHashSet()
        val newRefs = mutableListOf<FeedItemRef>()
        var nextPageKey: Long? = pageKey
        var error: Throwable? = null
        var pagesScanned = 0

        state.update { it.copy(isAppending = true, appendError = null) }

        try {
            val pagingSource = newPagingSource()
            while (pagesScanned < MAX_APPEND_PAGE_SCANS) {
                val page = try {
                    loadPage(pagingSource, pageKey)
                } catch (e: Throwable) {
                    if (e is CancellationException) throw e
                    if (source.isEndOfListing(e)) nextPageKey = null else error = e
                    break
                }

                pagesScanned++
                newRefs += acceptVisibleItems(page.data).filter(knownRefs::add)
                nextPageKey = page.nextKey
                if (newRefs.isNotEmpty()) break
                pageKey = page.nextKey ?: break
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            error = e
        }

        val appendedNextPageKey = if (error != null) state.value.nextPageKey else nextPageKey
        editTimeline({ timeline ->
            val existing = timeline.resolvedItems()
            val existingSet = existing.toHashSet()
            val appended = timeline.copy(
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
        return source.createPagingSource(ensureFiltersLoaded())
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
        val filters = source.resolveFilters()
        filters.requireValidFilters()
        val presetId = browseFeedService.feedsSnapshot().firstOrNull { it.id == feedId }?.presetId
        val original = browseFeedService.presetsSnapshot().firstOrNull { it.id == presetId }
        if (original != null && original.filters == initialFilterSnapshot) {
            browseFeedService.migratePresetFilters(original, filters.snapshot())
        }
        resolvedFilters = filters
        return filters
    }

    private fun acceptVisibleItems(items: List<T>): List<FeedItemRef> {
        val visibleItems = if (hideInLibraryItems) items.filterNot(source::isItemInLibrary) else items
        itemStore.seedAll(visibleItems)
        return visibleItems.map(source::itemRef)
    }

    private suspend fun normalizeTimeline() {
        val refs = state.value.itemRefs
        if (refs.isEmpty()) return

        val anchor = currentSavedAnchor
        val keptRefs = source.filterNonLibraryRefs(refs)

        val normalizedAnchor = anchor.takeIf {
            it.resolvedItem() == null || it.resolvedItem() in keptRefs
        } ?: SourceFeedAnchor()

        if (keptRefs == refs && normalizedAnchor == anchor) return

        if (keptRefs != refs) {
            editTimeline({ TimelineUpdate(it.retainingItems(keptRefs)) }) { normalized, _ ->
                normalized.copy(hasLoaded = keptRefs.isNotEmpty())
            }
        }

        if (normalizedAnchor != anchor) {
            currentSavedAnchor = normalizedAnchor
            savePosition(normalizedAnchor)
            state.update { it.copy(savedAnchor = normalizedAnchor) }
        }
    }

    /**
     * Applies [edit] to the current timeline and [andState] to the resulting state in one atomic update, then saves
     * the timeline. Both run again if the state changed in between, so they must not have side effects.
     */
    @IgnorableReturnValue
    private suspend fun editTimeline(
        edit: (SourceFeedTimeline) -> TimelineUpdate,
        andState: (State, TimelineUpdate) -> State = { edited, _ -> edited },
    ): TimelineUpdate {
        while (true) {
            val current = state.value
            val result = edit(current.timeline())
            if (state.compareAndSet(current, andState(current.withTimeline(result.timeline), result))) {
                persistTimeline()
                return result
            }
        }
    }

    // Saves whatever is current, under a lock, so a slower save can never overwrite a newer timeline.
    private suspend fun persistTimeline() {
        persistLock.withLock {
            val timeline = state.value.timeline()
            val previous = lastPersistedTimeline
            if (timeline == previous) return
            lastPersistedTimeline = timeline
            browseFeedService.saveTimeline(feedId = feedId, timeline = timeline)
            if (timeline.newItems != previous?.newItems) browseFeedService.saveNewItems(feedId, timeline.newItems)
        }
    }

    private fun savePosition(anchor: SourceFeedAnchor) {
        positionElsewhere.saving(anchor.resolvedItem())
        positionWrites.trySend(anchor)
    }

    /**
     * Follows the feed's stored state: the "seen before" line another device moved, or that resolved once its item
     * loaded here, replaces this device's, and the position goes to [positionElsewhere].
     */
    private fun onStoredState(stored: SourceFeedState) {
        if (stored.newItems != lastPersistedTimeline?.newItems) {
            state.update { it.copy(newItems = stored.newItems) }
            lastPersistedTimeline = lastPersistedTimeline?.copy(newItems = stored.newItems)
        }
        positionElsewhere.stored(stored)
    }

    private fun moveToPlaceElsewhere(item: FeedItemRef) {
        // What the feed showed here, even while it opened, unless that was the place itself
        val previous = currentSavedAnchor.takeIf {
            val previousItem = it.resolvedItem()
            previousItem != null && previousItem != item && previousItem in state.value.itemRefs
        }
        moveTo(SourceFeedAnchor.fromItem(item, scrollOffset = 0))
        _events.trySend(Event.MovedToPlaceElsewhere(previous))
    }

    /** Takes the reader back to [anchor], where they were before another device moved the feed, and keeps it. */
    fun returnTo(anchor: SourceFeedAnchor) {
        positionElsewhere.readerChose()
        moveTo(anchor)
        savePosition(anchor)
    }

    private fun moveTo(anchor: SourceFeedAnchor) {
        val item = anchor.resolvedItem() ?: return
        currentSavedAnchor = anchor
        state.update {
            it.copy(
                savedAnchor = anchor,
                positionRequest = PositionRequest(item, anchor.scrollOffset, (it.positionRequest?.id ?: 0) + 1),
            )
        }
    }

    /**
     * The item [key] once the timeline holds it: as it is, after a refresh of a chronological feed, which catches up
     * with the items already here, after filling the gaps such a refresh leaves, or after more of the feed's pages.
     * Those go on [REACH_PAGES_PAST] pages past [index], how many items the device that moved there had above it,
     * before the item counts as gone from the listing.
     */
    private suspend fun loadUntilReached(key: FeedItemKey, index: Int?): FeedReach {
        suspend fun reached(): FeedItemRef? {
            val position = browseFeedService.feedStateSnapshot(feedId).position?.takeIf { it.key == key }
            return position?.ref?.takeIf { it in state.value.itemRefs }
        }

        reached()?.let { return FeedReach.Reached(it) }
        state.update { it.copy(catchingUp = true) }
        try {
            val wasEmpty = state.value.itemRefs.isEmpty()
            if (chronological || wasEmpty) {
                refreshInternal(reportsNothingNew = false)
                if (state.value.error != null) return FeedReach.Failed
                // New items arrive above the ones already here, which stay below the place
                reached()?.let { return FeedReach.Reached(if (wasEmpty) withPageBelow(it) else it) }
            }
            // A refresh that found more new items than it loads leaves a gap above the older ones, and the other device
            // may have gone up into it. A gap ends where it meets items already here, so filling it stops by itself.
            while (true) {
                val gap = state.value.gaps.firstOrNull() ?: break
                loadGapInternal(gap, pagesLoaded = 0, pagingSource = null)
                reached()?.let { return FeedReach.Reached(it) }
                if (state.value.gapError != null || state.value.gaps.firstOrNull() == gap) return FeedReach.Failed
            }
            var pagesPast = 0
            while (pagesPast < REACH_PAGES_PAST && state.value.nextPageKey != null) {
                val loadedBefore = state.value.itemRefs.size
                appendInternal()
                reached()?.let { return FeedReach.Reached(withPageBelow(it)) }
                if (state.value.appendError != null) return FeedReach.Failed
                val loaded = state.value.itemRefs.size
                // A page that brings nothing new counts too, so a listing that repeats itself can't keep it loading.
                if (loaded == loadedBefore || loaded > (index ?: 0)) pagesPast++
            }
            return FeedReach.Gone
        } finally {
            state.update { it.copy(catchingUp = false) }
        }
    }

    // The item came with the last page loaded, so the list ends right below it and can't scroll it to the top of the
    // screen: the next page fills the screen under it.
    private suspend fun withPageBelow(item: FeedItemRef): FeedItemRef {
        if (state.value.nextPageKey != null) appendInternal()
        return item
    }

    @Immutable
    data class State(
        val itemRefs: List<FeedItemRef> = emptyList(),
        val nextPageKey: Long? = null,
        val gaps: List<SourceFeedGap> = emptyList(),
        val newItems: SourceFeedNewItems? = null,
        val savedAnchor: SourceFeedAnchor = SourceFeedAnchor(),
        val isRefreshing: Boolean = false,
        val isAppending: Boolean = false,
        val gapLoad: GapLoad? = null,
        val gapError: GapError? = null,
        val appendError: Throwable? = null,
        val hasLoaded: Boolean = false,
        /** Why the last refresh failed before it loaded anything. */
        val error: Throwable? = null,
        /** Whether the feed's stored items and position have been read; nothing is shown before. */
        val stateLoaded: Boolean = false,
        /** An item the feed should move to, the position another device moved to; see [positionShown]. */
        val positionRequest: PositionRequest? = null,
        /** Pages are loading toward a position another device moved to, which this device hasn't loaded yet. */
        val catchingUp: Boolean = false,
        val refreshedAt: Long? = null,
    ) {
        /** New items waiting above the "seen before" line, for the chip that jumps to them. */
        val newItemCount: Int
            get() = timeline().newItemCount()
    }

    sealed interface Event {
        /** A refresh the person asked for brought no items the feed didn't already show. */
        data object NoNewItems : Event

        /**
         * The feed went to where the reader was on another device; [previous] is what it showed here before, null when
         * that was the same place.
         */
        data class MovedToPlaceElsewhere(val previous: SourceFeedAnchor?) : Event

        /** Where the reader was on another device isn't in the feed, as far as it was loaded to look. */
        data object PlaceElsewhereNotFound : Event
    }

    /** A move to [item], [scrollOffset] as the feed's anchors keep it; [id] tells two moves to the same item apart. */
    @Immutable
    data class PositionRequest(val item: FeedItemRef, val scrollOffset: Int, val id: Int)

    /** The gap below [after] is loading; [pagesLoaded] of at most [CATCH_UP_PAGE_LIMIT] pages are in. */
    @Immutable
    data class GapLoad(
        val after: FeedItemRef,
        val pagesLoaded: Int,
    )

    @Immutable
    data class GapError(
        val gap: SourceFeedGap,
        val error: Throwable,
    )

    companion object {
        /** Pages one refresh or one tap on a gap loads before it leaves the rest as a gap. */
        const val CATCH_UP_PAGE_LIMIT = 10

        /**
         * Pages loaded past the depth another device moved to before its item counts as gone from the listing, which
         * changes order as days pass (a popular listing) or as new items arrive.
         */
        const val REACH_PAGES_PAST = 3

        private const val PAGE_SIZE = 25
        private const val MAX_APPEND_PAGE_SCANS = 10
    }
}

private fun FeedViewModel.State.timeline(): SourceFeedTimeline {
    return SourceFeedTimeline.fromItems(itemRefs, nextPageKey, gaps, newItems, refreshedAt)
}

private fun FeedViewModel.State.withTimeline(timeline: SourceFeedTimeline): FeedViewModel.State {
    return copy(
        itemRefs = timeline.resolvedItems(),
        nextPageKey = timeline.nextPageKey,
        gaps = timeline.gaps,
        newItems = timeline.newItems,
        refreshedAt = timeline.refreshedAt,
    )
}

private fun TimelineUpdate.refreshedAt(at: Long): TimelineUpdate = copy(timeline = timeline.copy(refreshedAt = at))
