package eu.kanade.tachiyomi.ui.browse.feed

import androidx.lifecycle.ViewModelStore
import androidx.paging.PagingSource
import androidx.paging.PagingState
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.SourceFeedAnchor
import eu.kanade.domain.source.model.SourceFeedGap
import eu.kanade.domain.source.model.SourceFeedTimeline
import eu.kanade.domain.source.service.BrowseFeedService
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.entry.EntryFilterList
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.base.viewmodel.createViewModel
import eu.kanade.tachiyomi.ui.browse.feed.timeline.ListingFeedPages
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.FakePreferenceStore

@OptIn(ExperimentalCoroutinesApi::class)
class ChronologicalFeedViewModelTest {

    @Test
    fun `a feed loads what is new at each visit and not while its tab is not visited`() = feedTest { viewModels ->
        val browseFeedService = feedService(SourcePreferences(FakePreferenceStore(), testJson))
        val pagingSource = RecordingPagingSource(pages = mapOf(null to pageResult(listOf(manga(1)), nextKey = null)))
        val visits = FeedVisits()
        val _ = viewModels.fakeFeedViewModel(
            feedId = FEED_ID,
            browseFeedService = browseFeedService,
            workerDispatcher = Dispatchers.Main,
            itemsById = mapOf(1L to manga(1)),
            pagingSourceFactory = { pagingSource },
            visits = visits.current,
        )

        try {
            // Composed in a tab that fades out, as while a profile switch opens the library
            advanceUntilIdle()
            pagingSource.loadKeys.size shouldBe 0

            visits.arrived()
            advanceUntilIdle()
            pagingSource.loadKeys.size shouldBe 1

            // Back from a series opened from the feed
            visits.arrived()
            advanceUntilIdle()
            pagingSource.loadKeys.size shouldBe 1

            visits.left()
            advanceUntilIdle()
            visits.arrived()
            advanceUntilIdle()
            pagingSource.loadKeys.size shouldBe 2
        } finally {
            viewModels.clear()
        }
    }

    @Test
    fun `a visit begun while older items load still brings what is new`() = feedTest { viewModels ->
        val browseFeedService = feedService(SourcePreferences(FakePreferenceStore(), testJson))
        val olderItems = CompletableDeferred<Unit>()
        val pagingSource = RecordingPagingSource(
            pages = mapOf(
                null to pageResult(listOf(manga(1)), nextKey = 2L),
                2L to pageResult(listOf(manga(2)), nextKey = null),
            ),
            beforeLoad = { key -> if (key == 2L) olderItems.await() },
        )
        val visits = FeedVisits()
        val viewModel = viewModels.fakeFeedViewModel(
            feedId = FEED_ID,
            browseFeedService = browseFeedService,
            workerDispatcher = Dispatchers.Main,
            itemsById = listOf(manga(1), manga(2)).associateBy { it.id },
            pagingSourceFactory = { pagingSource },
            visits = visits.current,
        )

        try {
            visits.arrived()
            advanceUntilIdle()
            viewModel.loadMore()
            advanceUntilIdle()
            visits.left()
            visits.arrived()
            advanceUntilIdle()
            pagingSource.loadKeys shouldBe listOf(null, 2L)

            olderItems.complete(Unit)
            advanceUntilIdle()
            pagingSource.loadKeys shouldBe listOf(null, 2L, null)
        } finally {
            viewModels.clear()
        }
    }

    @Test
    fun `init cleans saved favorites while preserving surviving anchor`() = feedTest { viewModels ->
        val preferences = SourcePreferences(FakePreferenceStore(), testJson)
        preferences.hideInLibraryItems.set(true)

        val browseFeedService = feedService(preferences)
        browseFeedService.saveTimeline(
            feedId = FEED_ID,
            timeline = SourceFeedTimeline.fromItems(
                listOf(
                    FeedItemRef(1L, EntryType.MANGA),
                    FeedItemRef(2L, EntryType.ANIME),
                ),
                nextPageKey = 2L,
            ),
        )
        browseFeedService.savePosition(FEED_ID, FeedItemRef(2L, EntryType.ANIME), index = 1, scrollOffset = 24)

        val viewModel = viewModels.fakeFeedViewModel(
            feedId = FEED_ID,
            browseFeedService = browseFeedService,
            workerDispatcher = Dispatchers.Main,
            itemsById = mapOf(
                1L to FakeItem(id = 1L, type = EntryType.MANGA, favorite = true),
                2L to FakeItem(id = 2L, type = EntryType.ANIME, favorite = false),
                3L to FakeItem(id = 3L, type = EntryType.ANIME, favorite = true),
                4L to FakeItem(id = 4L, type = EntryType.MANGA, favorite = false),
            ),
        )

        try {
            advanceUntilIdle()

            viewModel.state.value.itemRefs shouldBe listOf(FeedItemRef(2L, EntryType.ANIME))
            viewModel.state.value.savedAnchor shouldBe SourceFeedAnchor.fromItem(
                FeedItemRef(2L, EntryType.ANIME),
                scrollOffset = 24,
            )
            browseFeedService.timelineSnapshot(FEED_ID) shouldBe SourceFeedTimeline.fromItems(
                listOf(FeedItemRef(2L, EntryType.ANIME)),
                nextPageKey = 2L,
            )
            browseFeedService.feedStateSnapshot(FEED_ID).position?.ref shouldBe FeedItemRef(2L, EntryType.ANIME)
            browseFeedService.feedStateSnapshot(FEED_ID).scrollOffset shouldBe 24
        } finally {
            viewModels.clear()
        }
    }

    @Test
    fun `a catch-up that never reaches the saved items stops at the page limit and resumes from the gap`() =
        feedTest { viewModels ->
            val preferences = SourcePreferences(FakePreferenceStore(), testJson)
            val browseFeedService = feedService(preferences)
            val oldRef = FeedItemRef(10_000L, EntryType.MANGA)
            browseFeedService.saveTimeline(FEED_ID, SourceFeedTimeline.fromItems(listOf(oldRef), nextPageKey = 99L))
            // An endless listing: page n holds item n and always has a next page.
            val pagingSource = RecordingPagingSource(
                pages = (0L..40L).associate { key ->
                    (if (key == 0L) null else key) to pageResult(listOf(manga(key + 1)), nextKey = key + 1)
                },
            )
            val viewModel = viewModels.fakeFeedViewModel(
                feedId = FEED_ID,
                browseFeedService = browseFeedService,
                workerDispatcher = Dispatchers.Main,
                itemsById = (1L..41L).associateWith { manga(it) } + (oldRef.id to manga(oldRef.id)),
                pagingSourceFactory = { pagingSource },
            )

            try {
                advanceUntilIdle()

                val firstBatch = (1L..10L).map { FeedItemRef(it, EntryType.MANGA) }
                pagingSource.loadKeys.size shouldBe ListingFeedPages.CATCH_UP_PAGE_LIMIT
                viewModel.state.value.itemRefs shouldBe firstBatch + oldRef
                viewModel.state.value.gaps shouldBe listOf(SourceFeedGap(firstBatch.last(), nextPageKey = 10L))
                viewModel.state.value.newItemCount shouldBe 10
                browseFeedService.timelineSnapshot(FEED_ID).gaps shouldBe viewModel.state.value.gaps

                viewModel.loadGap(viewModel.state.value.gaps.single())
                advanceUntilIdle()

                pagingSource.loadKeys.size shouldBe ListingFeedPages.CATCH_UP_PAGE_LIMIT * 2
                viewModel.state.value.itemRefs shouldBe (1L..20L).map { FeedItemRef(it, EntryType.MANGA) } + oldRef
                viewModel.state.value.gaps.single().nextPageKey shouldBe 20L
            } finally {
                viewModels.clear()
            }
        }

    @Test
    fun `an empty page during a catch-up ends it instead of failing`() = feedTest { viewModels ->
        val preferences = SourcePreferences(FakePreferenceStore(), testJson)
        val browseFeedService = feedService(preferences)
        val oldRef = FeedItemRef(100L, EntryType.MANGA)
        browseFeedService.saveTimeline(FEED_ID, SourceFeedTimeline.fromItems(listOf(oldRef), nextPageKey = 99L))
        // Page 2 is missing, which the fake source reports like a catalogue's empty page.
        val pagingSource = RecordingPagingSource(
            pages = mapOf(
                null to pageResult(listOf(manga(1)), nextKey = 1L),
                1L to pageResult(listOf(manga(2)), nextKey = 2L),
            ),
        )
        val viewModel = viewModels.fakeFeedViewModel(
            feedId = FEED_ID,
            browseFeedService = browseFeedService,
            workerDispatcher = Dispatchers.Main,
            itemsById = listOf(1L, 2L, 100L).associateWith(::manga),
            pagingSourceFactory = { pagingSource },
        )

        try {
            advanceUntilIdle()

            viewModel.state.value.itemRefs shouldBe listOf(1L, 2L, 100L).map { FeedItemRef(it, EntryType.MANGA) }
            viewModel.state.value.gaps shouldBe emptyList()
            viewModel.state.value.gapError shouldBe null
            browseFeedService.timelineSnapshot(FEED_ID).nextPageKey shouldBe 99L
        } finally {
            viewModels.clear()
        }
    }

    @Test
    fun `a failed catch-up page keeps what loaded and retries from where it failed`() = feedTest { viewModels ->
        val preferences = SourcePreferences(FakePreferenceStore(), testJson)
        val browseFeedService = feedService(preferences)
        val oldRefs = listOf(FeedItemRef(100L, EntryType.MANGA), FeedItemRef(101L, EntryType.MANGA))
        browseFeedService.saveTimeline(FEED_ID, SourceFeedTimeline.fromItems(oldRefs, nextPageKey = 99L))
        var failures = 0
        val pagingSource = RecordingPagingSource(
            pages = mapOf(
                null to pageResult(listOf(manga(1), manga(2)), nextKey = 1L),
                1L to pageResult(listOf(manga(3), manga(100)), nextKey = 2L),
            ),
            beforeLoad = { key -> if (key == 1L && failures++ == 0) throw RateLimitedException() },
        )
        val viewModel = viewModels.fakeFeedViewModel(
            feedId = FEED_ID,
            browseFeedService = browseFeedService,
            workerDispatcher = Dispatchers.Main,
            itemsById = listOf(1L, 2L, 3L, 100L, 101L).associateWith(::manga),
            pagingSourceFactory = { pagingSource },
        )

        try {
            advanceUntilIdle()

            val loadedRefs = listOf(1L, 2L).map { FeedItemRef(it, EntryType.MANGA) }
            val gap = SourceFeedGap(loadedRefs.last(), nextPageKey = 1L)
            viewModel.state.value.itemRefs shouldBe loadedRefs + oldRefs
            viewModel.state.value.gapError?.gap shouldBe gap
            browseFeedService.timelineSnapshot(FEED_ID).items shouldBe loadedRefs + oldRefs

            viewModel.loadGap(gap)
            advanceUntilIdle()

            viewModel.state.value.itemRefs shouldBe
                listOf(1L, 2L, 3L).map { FeedItemRef(it, EntryType.MANGA) } + oldRefs
            viewModel.state.value.gaps shouldBe emptyList()
            viewModel.state.value.gapError shouldBe null
            pagingSource.loadKeys shouldBe listOf(null, 1L, 1L)
        } finally {
            viewModels.clear()
        }
    }

    companion object {
        private const val FEED_ID = TEST_FEED_ID
    }
}
