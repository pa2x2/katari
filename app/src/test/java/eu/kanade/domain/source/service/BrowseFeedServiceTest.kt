package eu.kanade.domain.source.service

import eu.kanade.domain.source.feed.FakeFeedStateRepository
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.FeedListingMode
import eu.kanade.domain.source.model.SourceFeed
import eu.kanade.domain.source.model.SourceFeedPreset
import eu.kanade.domain.source.model.SourceFeedTimeline
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.FakePreferenceStore

class BrowseFeedServiceTest {

    private val preferences = SourcePreferences(
        preferenceStore = FakePreferenceStore(),
        json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        },
    )
    private val service = BrowseFeedService(preferences, FakeFeedStateRepository(), { 1L })

    @Test
    fun `savePreset keeps timelines on rename and clears only feeds of a preset whose behavior changed`() = runTest {
        val updatedFeed = SourceFeed(id = "feed-1", sourceId = 1L, presetId = "preset")
        val untouchedFeed = SourceFeed(id = "feed-2", sourceId = 1L, presetId = "other")
        preferences.savedFeeds.set(listOf(updatedFeed, untouchedFeed))
        val updatedTimeline = SourceFeedTimeline(
            items = listOf(FeedItemRef(1L, EntryType.MANGA), FeedItemRef(2L, EntryType.MANGA)),
            nextPageKey = 3L,
        )
        val updatedPosition = FeedItemRef(2L, EntryType.MANGA)
        val untouchedTimeline = SourceFeedTimeline(
            items = listOf(FeedItemRef(4L, EntryType.MANGA), FeedItemRef(5L, EntryType.MANGA)),
            nextPageKey = 6L,
        )
        val untouchedPosition = FeedItemRef(5L, EntryType.MANGA)
        service.saveTimeline(updatedFeed.id, updatedTimeline)
        service.savePosition(updatedFeed.id, updatedPosition, index = 0, scrollOffset = 48)
        service.selectFeed(updatedFeed.id)
        service.saveTimeline(untouchedFeed.id, untouchedTimeline)
        service.savePosition(untouchedFeed.id, untouchedPosition, index = 0, scrollOffset = 12)
        val preset = SourceFeedPreset(
            id = "preset",
            sourceId = 1L,
            name = "Tracked",
            listingMode = FeedListingMode.Search,
            query = "frieren",
        )
        service.savePreset(preset)
        service.savePreset(preset.copy(id = "other", name = "Other", query = "dungeon"))

        service.savePreset(preset.copy(name = "Renamed"))

        service.timelineSnapshot(updatedFeed.id) shouldBe updatedTimeline
        service.feedStateSnapshot(updatedFeed.id).position?.ref shouldBe updatedPosition

        // The feed shown with the changed preset loads as soon as the preset changes, so its timeline must be gone by then
        var timelineWhenChanged: SourceFeedTimeline? = null
        val watcher = launch(UnconfinedTestDispatcher(testScheduler)) {
            preferences.savedFeedPresets.changes().collect { presets ->
                if (presets.any { it.query == "apothecary" }) {
                    timelineWhenChanged = service.timelineSnapshot(updatedFeed.id)
                }
            }
        }
        service.savePreset(preset.copy(name = "Renamed", query = "apothecary"))
        watcher.cancel()

        timelineWhenChanged shouldBe SourceFeedTimeline()
        service.timelineSnapshot(updatedFeed.id) shouldBe SourceFeedTimeline()
        service.feedStateSnapshot(updatedFeed.id).position shouldBe null
        // Which feed is picked has nothing to do with what it lists
        service.feedStateSnapshot(updatedFeed.id).selectedAt shouldNotBe null
        service.timelineSnapshot(untouchedFeed.id) shouldBe untouchedTimeline
        service.feedStateSnapshot(untouchedFeed.id).position?.ref shouldBe untouchedPosition
    }
}
