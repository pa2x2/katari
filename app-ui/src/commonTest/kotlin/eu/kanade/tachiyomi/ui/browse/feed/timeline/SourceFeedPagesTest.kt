package eu.kanade.tachiyomi.ui.browse.feed.timeline

import androidx.lifecycle.ViewModelStore
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.entry.EntryContentRating
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedAnchor
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedAnchorLostException
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedDirection
import eu.kanade.tachiyomi.ui.base.viewmodel.createViewModel
import eu.kanade.tachiyomi.ui.browse.feed.FeedItemFilter
import eu.kanade.tachiyomi.ui.browse.feed.FeedItemSource
import eu.kanade.tachiyomi.ui.browse.feed.FeedUse
import eu.kanade.tachiyomi.ui.browse.feed.FeedViewModel
import eu.kanade.tachiyomi.ui.browse.feed.TEST_FEED_ID
import eu.kanade.tachiyomi.ui.browse.feed.feedService
import eu.kanade.tachiyomi.ui.browse.feed.feedTest
import eu.kanade.tachiyomi.ui.browse.feed.testJson
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.FakePreferenceStore

@OptIn(ExperimentalCoroutinesApi::class)
class SourceFeedPagesTest {

    @Test
    fun `a refresh far behind loads every newer page, with no gap and no item twice`() = feedTest { viewModels ->
        val feed = FakeSourceFeed((10L downTo 1L).toList())
        val viewModel = viewModels.open(feed)
        try {
            advanceUntilIdle()
            viewModel.ids() shouldBe listOf(10L, 9L, 8L)

            feed.items = (20L downTo 1L).toList()
            viewModel.refresh()
            advanceUntilIdle()
            viewModel.ids() shouldBe (20L downTo 8L).toList()
            viewModel.state.value.gaps shouldBe emptyList()
            viewModel.state.value.newItems?.firstSeen shouldBe ref(10L)

            viewModel.loadMore()
            advanceUntilIdle()
            viewModel.ids() shouldBe (20L downTo 5L).toList()
        } finally {
            viewModels.clear()
        }
    }

    @Test
    fun `items the site took down stay, and paging goes on from the next one`() = feedTest { viewModels ->
        val feed = FakeSourceFeed((10L downTo 1L).toList())
        val viewModel = viewModels.open(feed)
        try {
            advanceUntilIdle()

            feed.items = listOf(12L, 11L, 9L, 7L, 6L, 5L, 4L)
            viewModel.refresh()
            advanceUntilIdle()
            viewModel.ids() shouldBe listOf(12L, 11L, 10L, 9L, 8L)

            viewModel.loadMore()
            advanceUntilIdle()
            viewModel.ids() shouldBe listOf(12L, 11L, 10L, 9L, 8L, 7L, 6L, 5L)
        } finally {
            viewModels.clear()
        }
    }

    private fun ViewModelStore.open(feed: FakeSourceFeed): FeedViewModel<FeedItemRef> = createViewModel {
        FeedViewModel(
            feedId = TEST_FEED_ID,
            browseFeedService = feedService(SourcePreferences(FakePreferenceStore(), testJson)),
            filter = FeedItemFilter(hideInLibraryItems = false, highestContentRating = EntryContentRating.ADULTS),
            source = RefItems,
            pages = SourceFeedPages(load = feed::page),
            use = FeedUse(),
            visits = MutableStateFlow(1),
            workerDispatcher = Dispatchers.Main,
        )
    }

    private fun FeedViewModel<*>.ids() = state.value.itemRefs.map(FeedItemRef::id)
}

/** A source's feed of [items], newest first, paged three at a time; an item gone from [items] is lost to the site. */
private class FakeSourceFeed(var items: List<Long>) {

    fun page(direction: EntryFeedDirection, anchor: EntryFeedAnchor?): SourceFeedPage<FeedItemRef> {
        val index = anchor?.let { items.indexOf(it.key.toLong()) }
        if (index == -1) throw EntryFeedAnchorLostException()
        val (slice, hasMore) = when (direction) {
            EntryFeedDirection.NEWEST -> items.take(PAGE_SIZE) to (items.size > PAGE_SIZE)
            EntryFeedDirection.NEWER -> {
                val start = maxOf(0, index!! - PAGE_SIZE)
                items.subList(start, index) to (start > 0)
            }
            EntryFeedDirection.OLDER -> {
                val older = items.drop(index!! + 1)
                older.take(PAGE_SIZE) to (older.size > PAGE_SIZE)
            }
        }
        return SourceFeedPage(
            items = slice.map(::ref),
            hasMore = hasMore,
            newest = slice.firstOrNull()?.let(::anchor),
            oldest = slice.lastOrNull()?.let(::anchor),
        )
    }

    private fun anchor(id: Long) = EntryFeedAnchor(id.toString(), "cursor-$id")

    companion object {
        const val PAGE_SIZE = 3
    }
}

private object RefItems : FeedItemSource<FeedItemRef> {
    override suspend fun observeItems(refs: List<FeedItemRef>): Flow<List<FeedItemRef>> = flowOf(refs)

    override fun itemRef(item: FeedItemRef): FeedItemRef = item

    override fun isShown(item: FeedItemRef, filter: FeedItemFilter): Boolean = true

    override suspend fun filterShownRefs(refs: List<FeedItemRef>, filter: FeedItemFilter): List<FeedItemRef> = refs
}

private fun ref(id: Long) = FeedItemRef(id, EntryType.MANGA, key = id.toString(), cursor = "cursor-$id")
