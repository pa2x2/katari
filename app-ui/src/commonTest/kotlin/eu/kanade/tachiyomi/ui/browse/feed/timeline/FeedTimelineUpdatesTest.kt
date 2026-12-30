package eu.kanade.tachiyomi.ui.browse.feed.timeline

import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.SourceFeedGap
import eu.kanade.domain.source.model.SourceFeedNewItems
import eu.kanade.domain.source.model.SourceFeedTimeline
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class FeedTimelineUpdatesTest {

    @Test
    fun `items pushed down by new uploads are not added twice when a gap loads`() {
        val saved = SourceFeedTimeline.fromItems(refs(100, 101), nextPageKey = 9L)

        val refreshed = saved.withRefreshPage(refs(1, 2), nextPageKey = 2L)
        refreshed.gap shouldBe SourceFeedGap(ref(2), nextPageKey = 2L)

        // Uploads since page 1 shifted item 2 onto page 2; item 100 is where the saved timeline resumes.
        val filled = refreshed.timeline.withGapPage(refreshed.gap!!, refs(2, 3, 100, 101), nextPageKey = 3L)

        filled.gap shouldBe null
        filled.added shouldBe refs(3)
        filled.timeline.items shouldBe refs(1, 2, 3, 100, 101)
        filled.timeline.gaps shouldBe emptyList()
        filled.timeline.nextPageKey shouldBe 9L
    }

    @Test
    fun `items listed below one that moved up are new, not taken for the saved timeline`() {
        // The reader had seen up to item 101; since then a latest-updates listing moved 101 and 102 up as they changed.
        val saved = SourceFeedTimeline.fromItems(
            items = refs(101, 100, 102),
            nextPageKey = 9L,
            newItems = SourceFeedNewItems(firstSeen = ref(101), viewed = true, seenThrough = ref(101)),
        )

        val refreshed = saved.withRefreshPage(refs(101, 1, 2), nextPageKey = 2L)
        refreshed.added shouldBe refs(101, 1, 2)
        refreshed.gap shouldBe SourceFeedGap(ref(2), nextPageKey = 2L)

        val filled = refreshed.timeline.withGapPage(refreshed.gap!!, refs(3, 102, 4, 100), nextPageKey = 3L)

        filled.gap shouldBe null
        filled.timeline.items shouldBe refs(101, 1, 2, 3, 102, 4, 100)
        filled.timeline.newItems shouldBe SourceFeedNewItems(firstSeen = ref(100))
    }

    @Test
    fun `refreshes the reader has not looked at keep adding to the new items`() {
        val saved = SourceFeedTimeline.fromItems(refs(100), nextPageKey = null)

        val first = saved.withRefreshPage(refs(2, 100), nextPageKey = null).timeline
        val second = first.withRefreshPage(refs(1, 2), nextPageKey = null).timeline
        second.newItems shouldBe SourceFeedNewItems(firstSeen = ref(100))

        // Item 1 arrived while the reader was reaching item 2, then the newest on their screen
        second.withNewItemsViewed(newest = ref(2)) shouldBe second

        val afterLooking = second.withNewItemsViewed(
            newest = ref(1),
        ).withRefreshPage(refs(0, 1), nextPageKey = null).timeline
        afterLooking.newItems shouldBe SourceFeedNewItems(firstSeen = ref(1))
    }

    @Test
    fun `only what arrived since new items were last on screen waits to be shown`() {
        val partlySeen = SourceFeedTimeline.fromItems(
            items = refs(2, 3, 100, 101),
            nextPageKey = null,
            newItems = SourceFeedNewItems(firstSeen = ref(100)),
        )

        val refreshed = partlySeen.withRefreshPage(refs(2, 1), nextPageKey = 2L)
        val waitingAbove = partlySeen.arrivalsWaitAbove(waitingAbove = null, refreshed)
        waitingAbove shouldBe ref(3)

        val filled = refreshed.timeline.withGapPage(refreshed.gap!!, refs(3, 4, 100), nextPageKey = 3L)
        refreshed.timeline.arrivalsWaitAbove(waitingAbove, filled) shouldBe ref(100)
    }

    @Test
    fun `new items another device found are not viewed on one that has none of them yet`() {
        val synced = SourceFeedTimeline.fromItems(
            items = refs(100, 101),
            nextPageKey = null,
            newItems = SourceFeedNewItems(firstSeen = ref(100)),
        )

        synced.withNewItemsViewed(newest = ref(100)).newItems shouldBe SourceFeedNewItems(firstSeen = ref(100))
    }

    @Test
    fun `a line carried into a refresh never sits above the items it brought`() {
        // Another device saw item 50 moved up the listing; this one had passed it further down, or never listed it.
        val synced = SourceFeedTimeline.fromItems(
            items = refs(100, 101),
            nextPageKey = null,
            newItems = SourceFeedNewItems(firstSeen = ref(50)),
        )

        val catchingUp = synced.withRefreshPage(refs(1, 2), nextPageKey = 2L)
        catchingUp.timeline.withLineSettledAt(ref(100)).newItems shouldBe SourceFeedNewItems(firstSeen = ref(50))
        val caughtUp = catchingUp.timeline.withGapPage(catchingUp.gap!!, refs(3, 100), nextPageKey = 3L).timeline
        caughtUp.withLineSettledAt(ref(100)).newItems shouldBe SourceFeedNewItems(firstSeen = ref(100))

        val listedAbove = synced.withRefreshPage(refs(50, 1, 100), nextPageKey = 2L).timeline
        listedAbove.withLineSettledAt(ref(100)).newItems shouldBe SourceFeedNewItems(firstSeen = ref(100))

        val ownBatch = SourceFeedTimeline.fromItems(
            items = refs(2, 100),
            nextPageKey = null,
            newItems = SourceFeedNewItems(firstSeen = ref(100)),
        ).withRefreshPage(refs(1, 2), nextPageKey = 2L).timeline
        ownBatch.withLineSettledAt(ref(2)).newItems shouldBe SourceFeedNewItems(firstSeen = ref(100))
    }

    @Test
    fun `dropping items keeps the gap and the new-items boundary between the remaining ones`() {
        val timeline = SourceFeedTimeline.fromItems(
            items = refs(1, 2, 3, 4),
            nextPageKey = null,
            gaps = listOf(SourceFeedGap(ref(2), nextPageKey = 5L)),
            newItems = SourceFeedNewItems(firstSeen = ref(3)),
        )

        val retained = timeline.retainingItems(refs(1, 4))

        retained.gaps shouldBe listOf(SourceFeedGap(ref(1), nextPageKey = 5L))
        retained.newItems shouldBe SourceFeedNewItems(firstSeen = ref(4))
    }

    private fun ref(id: Long) = FeedItemRef(id, EntryType.MANGA)

    private fun refs(vararg ids: Long) = ids.map(::ref)
}
