package eu.kanade.tachiyomi.ui.browse.feed

import eu.kanade.domain.source.feed.FakeFeedStateRepository
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.SourceFeedAnchor
import eu.kanade.domain.source.model.SourceFeedTimeline
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.FakePreferenceStore

/** A feed following the position another device moved it to. */
@OptIn(ExperimentalCoroutinesApi::class)
class FeedPositionElsewhereTest {

    @Test
    fun `a position from elsewhere waits while the feeds are in use, and the reader's own scroll replaces it`() =
        feedTest { viewModels ->
            val feedStates = FakeFeedStateRepository()
            val browseFeedService = feedService(SourcePreferences(FakePreferenceStore(), testJson), feedStates)
            val refs = (1L..5L).map { FeedItemRef(it, EntryType.MANGA) }
            browseFeedService.saveTimeline(TEST_FEED_ID, SourceFeedTimeline.fromItems(refs, nextPageKey = null))
            val use = FeedUse(now = { testScheduler.currentTime })
            val viewModel = viewModels.fakeFeedViewModel(
                feedId = TEST_FEED_ID,
                browseFeedService = browseFeedService,
                workerDispatcher = Dispatchers.Main,
                itemsById = (1L..5L).associateWith(::manga),
                use = use,
            )

            try {
                runCurrent()
                use.used()
                feedStates.moveElsewhere(TEST_PROFILE_ID, TEST_FEED_ID, refs[3], index = 3)
                advanceTimeBy(FeedUse.IDLE_MILLIS / 2)
                viewModel.state.value.positionRequest shouldBe null

                advanceTimeBy(FeedUse.IDLE_MILLIS / 2 + 1)
                viewModel.state.value.positionRequest?.item shouldBe refs[3]
                viewModel.positionShown(viewModel.state.value.positionRequest!!)

                // The feed moving by itself after that, as items load above, is no move of the reader's: it doesn't
                // send the other device back.
                viewModel.saveAnchor(refs[2], scrollOffset = 0)
                advanceUntilIdle()
                browseFeedService.feedStateSnapshot(TEST_FEED_ID).position?.ref shouldBe refs[3]

                use.used()
                feedStates.moveElsewhere(TEST_PROFILE_ID, TEST_FEED_ID, refs[4], index = 4)
                runCurrent()
                use.used()
                viewModel.saveAnchor(refs[1], scrollOffset = 8)
                advanceUntilIdle()

                viewModel.state.value.positionRequest shouldBe null
                browseFeedService.feedStateSnapshot(TEST_FEED_ID).position?.ref shouldBe refs[1]
            } finally {
                viewModels.clear()
            }
        }

    @Test
    fun `undoing a move from elsewhere goes back to the reader's place and keeps it there`() =
        feedTest { viewModels ->
            val feedStates = FakeFeedStateRepository()
            val browseFeedService = feedService(SourcePreferences(FakePreferenceStore(), testJson), feedStates)
            val refs = (1L..5L).map { FeedItemRef(it, EntryType.MANGA) }
            browseFeedService.saveTimeline(TEST_FEED_ID, SourceFeedTimeline.fromItems(refs, nextPageKey = null))
            val use = FeedUse(now = { testScheduler.currentTime })
            val viewModel = viewModels.fakeFeedViewModel(
                feedId = TEST_FEED_ID,
                browseFeedService = browseFeedService,
                workerDispatcher = Dispatchers.Main,
                itemsById = (1L..5L).associateWith(::manga),
                use = use,
            )
            val events = mutableListOf<FeedViewModel.Event>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.events.toList(events) }

            try {
                runCurrent()
                use.used()
                viewModel.saveAnchor(refs[1], scrollOffset = 8)
                runCurrent()
                feedStates.moveElsewhere(TEST_PROFILE_ID, TEST_FEED_ID, refs[3], index = 3)
                advanceTimeBy(FeedUse.IDLE_MILLIS + 1)
                val moved = events.single() as FeedViewModel.Event.MovedToPlaceElsewhere
                moved.previous shouldBe SourceFeedAnchor.fromItem(refs[1], scrollOffset = 8)

                // Undo comes from the message, not from using the feed, and still counts as the reader's choice
                viewModel.returnTo(moved.previous!!)
                advanceUntilIdle()

                viewModel.state.value.positionRequest?.item shouldBe refs[1]
                browseFeedService.feedStateSnapshot(TEST_FEED_ID).position?.ref shouldBe refs[1]
            } finally {
                viewModels.clear()
            }
        }

    @Test
    fun `opening a feed deep in it from elsewhere loads pages until it holds the item, and the page below it`() =
        feedTest { viewModels ->
            val feedStates = FakeFeedStateRepository()
            val browseFeedService = feedService(SourcePreferences(FakePreferenceStore(), testJson), feedStates)
            feedStates.moveElsewhere(TEST_PROFILE_ID, TEST_FEED_ID, FeedItemRef(40L, EntryType.MANGA), index = 39)
            val pagingSource = RecordingPagingSource(
                pages = (0L..15L).associate { key ->
                    (if (key == 0L) null else key) to
                        pageResult((key * 3 + 1..key * 3 + 3).map(::manga), nextKey = key + 1)
                },
            )
            val viewModel = viewModels.fakeFeedViewModel(
                feedId = TEST_FEED_ID,
                browseFeedService = browseFeedService,
                workerDispatcher = Dispatchers.Main,
                itemsById = (1L..48L).associateWith(::manga),
                pagingSourceFactory = { pagingSource },
            )

            try {
                advanceUntilIdle()

                viewModel.state.value.positionRequest?.item shouldBe FeedItemRef(40L, EntryType.MANGA)
                pagingSource.loadKeys shouldBe listOf(null) + (1L..14L)
            } finally {
                viewModels.clear()
            }
        }

    @Test
    fun `a position further up than one refresh reaches is found by filling the gap the refresh left`() =
        feedTest { viewModels ->
            val feedStates = FakeFeedStateRepository()
            val browseFeedService = feedService(SourcePreferences(FakePreferenceStore(), testJson), feedStates)
            val oldRef = FeedItemRef(10_000L, EntryType.MANGA)
            browseFeedService.saveTimeline(
                TEST_FEED_ID,
                SourceFeedTimeline.fromItems(listOf(oldRef), nextPageKey = 99L),
            )
            // The other device refreshed through every new item and scrolled up to item 15.
            feedStates.moveElsewhere(TEST_PROFILE_ID, TEST_FEED_ID, FeedItemRef(15L, EntryType.MANGA), index = 14)
            // Page n holds new item n + 1, more than one refresh loads before it leaves the rest as a gap.
            val pagingSource = RecordingPagingSource(
                pages = (0L..40L).associate { key ->
                    (if (key == 0L) null else key) to pageResult(listOf(manga(key + 1)), nextKey = key + 1)
                },
            )
            val viewModel = viewModels.fakeFeedViewModel(
                feedId = TEST_FEED_ID,
                browseFeedService = browseFeedService,
                workerDispatcher = Dispatchers.Main,
                itemsById = (1L..41L).associateWith(::manga) + (oldRef.id to manga(oldRef.id)),
                pagingSourceFactory = { pagingSource },
            )

            try {
                advanceUntilIdle()

                viewModel.state.value.positionRequest?.item shouldBe FeedItemRef(15L, EntryType.MANGA)
                // Up through the gap, and never down below the items already here
                pagingSource.loadKeys shouldBe listOf(null) + (1L..19L)
                viewModel.state.value.itemRefs.last() shouldBe oldRef
            } finally {
                viewModels.clear()
            }
        }

    @Test
    fun `a position the feed doesn't list is looked for until it is, once, and a failed page isn't that`() =
        feedTest { viewModels ->
            val feedStates = FakeFeedStateRepository()
            val browseFeedService = feedService(SourcePreferences(FakePreferenceStore(), testJson), feedStates)
            feedStates.moveElsewhere(TEST_PROFILE_ID, TEST_FEED_ID, FeedItemRef(999L, EntryType.MANGA), index = 2)
            var offline = true
            val pagingSource = RecordingPagingSource(
                pages = (0L..15L).associate { key ->
                    (if (key == 0L) null else key) to
                        pageResult((key * 3 + 1..key * 3 + 3).map(::manga), nextKey = key + 1)
                },
                beforeLoad = { key -> if (offline && key != null) throw RateLimitedException() },
            )
            fun open() = viewModels.fakeFeedViewModel(
                feedId = TEST_FEED_ID,
                browseFeedService = browseFeedService,
                workerDispatcher = Dispatchers.Main,
                itemsById = (1L..48L).associateWith(::manga),
                pagingSourceFactory = { pagingSource },
            )

            try {
                // Each open stays at the top of the feed, as there is nowhere to move to
                open().run {
                    advanceUntilIdle()
                    state.value.positionRequest shouldBe null
                }
                browseFeedService.feedStateSnapshot(TEST_FEED_ID).positionMissed shouldBe false
                viewModels.clear()

                offline = false
                open().run {
                    advanceUntilIdle()
                    state.value.positionRequest shouldBe null
                }
                browseFeedService.feedStateSnapshot(TEST_FEED_ID).positionMissed shouldBe true
                viewModels.clear()

                pagingSource.loadKeys.clear()
                open().run {
                    advanceUntilIdle()
                    state.value.positionRequest shouldBe null
                }
                pagingSource.loadKeys.filterNotNull() shouldBe emptyList()
            } finally {
                viewModels.clear()
            }
        }

    @Test
    fun `a position a failed page kept from being reached is looked for at the next visit, unless the reader moved`() =
        feedTest { viewModels ->
            val feedStates = FakeFeedStateRepository()
            val browseFeedService = feedService(SourcePreferences(FakePreferenceStore(), testJson), feedStates)
            val first = FeedItemRef(8L, EntryType.MANGA)
            feedStates.moveElsewhere(TEST_PROFILE_ID, TEST_FEED_ID, first, index = 7)
            var offline = true
            val pagingSource = RecordingPagingSource(
                pages = (0L..15L).associate { key ->
                    (if (key == 0L) null else key) to
                        pageResult((key * 3 + 1..key * 3 + 3).map(::manga), nextKey = key + 1)
                },
                beforeLoad = { key -> if (offline && key != null) throw RateLimitedException() },
            )
            val use = FeedUse(now = { testScheduler.currentTime })
            val visits = FeedVisits()
            val viewModel = viewModels.fakeFeedViewModel(
                feedId = TEST_FEED_ID,
                browseFeedService = browseFeedService,
                workerDispatcher = Dispatchers.Main,
                itemsById = (1L..48L).associateWith(::manga),
                pagingSourceFactory = { pagingSource },
                use = use,
                visits = visits.current,
            )
            fun visitAgain() {
                visits.left()
                visits.arrived()
                advanceUntilIdle()
            }

            try {
                visits.arrived()
                advanceUntilIdle()
                viewModel.state.value.positionRequest shouldBe null

                offline = false
                visitAgain()
                viewModel.state.value.positionRequest?.item shouldBe first
                viewModel.positionShown(viewModel.state.value.positionRequest!!)

                offline = true
                feedStates.moveElsewhere(TEST_PROFILE_ID, TEST_FEED_ID, FeedItemRef(30L, EntryType.MANGA), index = 29)
                advanceUntilIdle()
                use.used()
                viewModel.saveAnchor(FeedItemRef(2L, EntryType.MANGA), scrollOffset = 0)
                advanceUntilIdle()

                offline = false
                visitAgain()
                viewModel.state.value.positionRequest shouldBe null
            } finally {
                viewModels.clear()
            }
        }
}
