package eu.kanade.tachiyomi.ui.browse.feed

import androidx.lifecycle.ViewModelStore
import androidx.paging.PagingSource
import androidx.paging.PagingState
import eu.kanade.domain.source.feed.FakeFeedStateRepository
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.SourceFeed
import eu.kanade.domain.source.service.BrowseFeedService
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.entry.EntryContentRating
import eu.kanade.tachiyomi.source.entry.EntryFilterList
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.base.viewmodel.createViewModel
import eu.kanade.tachiyomi.ui.browse.feed.timeline.FeedListing
import eu.kanade.tachiyomi.ui.browse.feed.timeline.ListingFeedPages
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json

// The feed view models' tests share these: a profile with one saved feed, and a source that pages fake items.

internal const val TEST_FEED_ID = "feed"
internal const val TEST_PROFILE_ID = 1L

internal val testJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

/** The feed service of a profile that saved the feed [TEST_FEED_ID], storing its state in [feedStates]. */
internal fun feedService(
    preferences: SourcePreferences,
    feedStates: FakeFeedStateRepository = FakeFeedStateRepository(),
): BrowseFeedService {
    preferences.savedFeeds.set(listOf(SourceFeed(id = TEST_FEED_ID, sourceId = 1L, presetId = "preset")))
    return BrowseFeedService(preferences, feedStates, { TEST_PROFILE_ID })
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun feedTest(testBody: suspend TestScope.(ViewModelStore) -> Unit) = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    Dispatchers.setMain(dispatcher)
    try {
        testBody(ViewModelStore())
    } finally {
        Dispatchers.resetMain()
    }
}

internal data class FakeItem(
    val id: Long,
    val type: EntryType,
    val favorite: Boolean,
)

internal fun ViewModelStore.fakeFeedViewModel(
    feedId: String,
    browseFeedService: BrowseFeedService,
    workerDispatcher: CoroutineDispatcher,
    itemsById: Map<Long, FakeItem> = emptyMap(),
    pagingSourceFactory: () -> RecordingPagingSource<FakeItem> = { RecordingPagingSource(emptyMap()) },
    use: FeedUse = FeedUse(),
    hideInLibraryItems: Boolean = true,
    visits: StateFlow<Int?> = MutableStateFlow(1),
) = createViewModel {
    val source = FakeFeedItemSource(itemsById, pagingSourceFactory)
    FeedViewModel(
        feedId = feedId,
        chronological = true,
        browseFeedService = browseFeedService,
        filter = FeedItemFilter(hideInLibraryItems, EntryContentRating.ADULTS),
        source = source,
        pages = ListingFeedPages(
            feedId = feedId,
            initialFilterSnapshot = emptyList(),
            chronological = true,
            browseFeedService = browseFeedService,
            listing = source,
        ),
        use = use,
        visits = visits,
        workerDispatcher = workerDispatcher,
    )
}

internal class FakeFeedItemSource(
    private val itemsById: Map<Long, FakeItem>,
    private val pagingSourceFactory: () -> RecordingPagingSource<FakeItem>,
) : FeedItemSource<FakeItem>, FeedListing<FakeItem> {

    override suspend fun observeItems(refs: List<FeedItemRef>): Flow<List<FakeItem>> {
        return flowOf(refs.mapNotNull { itemsById[it.id] })
    }

    override suspend fun resolveFilters(): EntryFilterList = EntryFilterList()

    override fun createPagingSource(filters: EntryFilterList): PagingSource<Long, FakeItem> {
        return pagingSourceFactory()
    }

    override fun itemRef(item: FakeItem): FeedItemRef {
        return FeedItemRef(item.id, item.type)
    }

    override fun isShown(item: FakeItem, filter: FeedItemFilter): Boolean {
        return !(filter.hideInLibraryItems && item.favorite)
    }

    override suspend fun filterShownRefs(refs: List<FeedItemRef>, filter: FeedItemFilter): List<FeedItemRef> {
        return refs.filter { ref ->
            val item = itemsById[ref.id] ?: return@filter false
            isShown(item, filter)
        }
    }

    override fun isEndOfListing(error: Throwable): Boolean = error is NoResultsException
}

internal class RecordingPagingSource<T : Any>(
    private val pages: Map<Long?, PagingSource.LoadResult.Page<Long, T>>,
    private val beforeLoad: suspend (Long?) -> Unit = {},
) : PagingSource<Long, T>() {

    val loadKeys = mutableListOf<Long?>()

    override suspend fun load(params: LoadParams<Long>): LoadResult<Long, T> {
        loadKeys += params.key
        beforeLoad(params.key)
        return pages[params.key]
            ?: LoadResult.Error(NoResultsException())
    }

    override fun getRefreshKey(state: PagingState<Long, T>): Long? = null
}

internal class NoResultsException : Exception()

internal class RateLimitedException : Exception()

internal fun manga(id: Long) = FakeItem(id = id, type = EntryType.MANGA, favorite = false)

internal fun <T : Any> pageResult(data: List<T>, nextKey: Long?): PagingSource.LoadResult.Page<Long, T> {
    return PagingSource.LoadResult.Page(
        data = data,
        prevKey = null,
        nextKey = nextKey,
    )
}
