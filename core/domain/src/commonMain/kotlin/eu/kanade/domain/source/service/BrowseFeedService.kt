package eu.kanade.domain.source.service

import eu.kanade.domain.source.feed.FeedItemKey
import eu.kanade.domain.source.feed.FeedStateRepository
import eu.kanade.domain.source.feed.SourceFeedState
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.FilterStateNode
import eu.kanade.domain.source.model.SourceFeed
import eu.kanade.domain.source.model.SourceFeedContentMode
import eu.kanade.domain.source.model.SourceFeedNewItems
import eu.kanade.domain.source.model.SourceFeedPreset
import eu.kanade.domain.source.model.SourceFeedSummary
import eu.kanade.domain.source.model.SourceFeedTimeline
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

private val presetMutationLock = Mutex()

/**
 * A profile's saved feeds, their presets, and what each feed shows: its loaded items, kept in this device's
 * preferences, and where the person is in it ([SourceFeedState]), which syncs.
 */
class BrowseFeedService(
    private val preferences: SourcePreferences,
    private val feedStates: FeedStateRepository,
    /** The profile [preferences] belong to. */
    private val profileId: () -> Long,
    private val profilePreferences: ProfileSourcePreferences? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    fun forProfile(profileId: Long): BrowseFeedService {
        val preferences = profilePreferences?.forProfile(profileId) ?: return this
        return BrowseFeedService(preferences, feedStates, { profileId }, clock = clock)
    }

    fun presetsSnapshot(): List<SourceFeedPreset> = preferences.savedFeedPresets.get()

    fun feedsSnapshot(): List<SourceFeed> = preferences.savedFeeds.get()

    fun presets(): Flow<List<SourceFeedPreset>> {
        return preferences.savedFeedPresets.changes()
    }

    fun feeds(): Flow<List<SourceFeed>> {
        return preferences.savedFeeds.changes()
    }

    /** The saved feeds, with the feed of each content mode picked last on any device. */
    fun state(): Flow<State> {
        return combine(presets(), feeds(), feedStates.subscribeSelections(profileId())) { presets, feeds, selections ->
            fun selected(mode: SourceFeedContentMode) = feeds
                .filter { it.contentMode == mode && it.id in selections }
                .maxByOrNull { selections.getValue(it.id) }
                ?.id
            State(
                presets = presets,
                feeds = feeds,
                selectedFeedId = selected(SourceFeedContentMode.Browse),
                selectedVideoFeedId = selected(SourceFeedContentMode.Video),
            )
        }
    }

    suspend fun migratePresetFilters(original: SourceFeedPreset, filters: List<FilterStateNode>) {
        presetMutationLock.withLock {
            if (original.filters == filters) return
            val current = preferences.savedFeedPresets.get()
            if (current.firstOrNull { it.id == original.id } != original) return
            preferences.savedFeedPresets.set(
                current.map { if (it.id == original.id) it.copy(filters = filters) else it },
            )
        }
    }

    suspend fun savePreset(preset: SourceFeedPreset) {
        presetMutationLock.withLock {
            val existingPresets = preferences.savedFeedPresets.get()
            val previousPreset = existingPresets.firstOrNull { it.id == preset.id }
            // Cleared before the preset changes: a feed shown with the new preset starts loading at once, and a clear
            // after it would wipe the first page it loaded
            if (previousPreset != null && previousPreset.feedBehaviorChanged(preset)) {
                preferences.savedFeeds.get()
                    .filter { it.presetId == preset.id }
                    .forEach { clearTimeline(it.id) }
            }
            preferences.savedFeedPresets.set(
                existingPresets
                    .filterNot { it.id == preset.id }
                    .plus(preset)
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }),
            )
        }
    }

    suspend fun removePreset(presetId: String) {
        presetMutationLock.withLock {
            preferences.savedFeedPresets.set(
                preferences.savedFeedPresets.get().filterNot { it.id == presetId },
            )

            val (removed, remaining) = preferences.savedFeeds.get().partition { it.presetId == presetId }
            preferences.savedFeeds.set(remaining)
            removed.forEach { forget(it.id) }
        }
    }

    /**
     * Adds a feed of [presetId], or turns on the one there is, and shows it; returns the feed's id. A feed added while
     * [sourceOffersFeeds] needn't say that its source offers feeds of its own.
     */
    suspend fun addFeed(
        sourceId: Long,
        presetId: String,
        contentMode: SourceFeedContentMode = SourceFeedContentMode.Browse,
        sourceOffersFeeds: Boolean = false,
    ): String {
        val feeds = preferences.savedFeeds.get()
        val existing = feeds.firstOrNull {
            it.contentMode == contentMode && it.sourceId == sourceId && it.presetId == presetId
        }
        if (existing != null) {
            updateFeed(existing.copy(enabled = true))
            return existing.id
        }
        val feed = SourceFeed(
            id = UUID.randomUUID().toString(),
            contentMode = contentMode,
            sourceId = sourceId,
            presetId = presetId,
            enabled = true,
            sourceFeedsNoted = sourceOffersFeeds,
        )
        preferences.savedFeeds.set(feeds + feed)
        selectFeed(feed.id)
        return feed.id
    }

    suspend fun updateFeed(feed: SourceFeed) {
        preferences.savedFeeds.set(
            preferences.savedFeeds.get().map { if (it.id == feed.id) feed else it },
        )
        if (feed.enabled) selectFeed(feed.id)
    }

    fun renameFeed(feedId: String, title: String?) {
        preferences.savedFeeds.set(
            preferences.savedFeeds.get().map { if (it.id == feedId) it.copy(title = title) else it },
        )
    }

    /** Removes the feed and returns what [restoreFeed] needs to put it back, or null if it did not exist. */
    suspend fun removeFeed(feedId: String): RemovedFeed? {
        val feeds = preferences.savedFeeds.get()
        val index = feeds.indexOfFirst { it.id == feedId }
        if (index == -1) return null
        val timeline = preferences.feedTimeline(feedId)
        val removedTimeline = timeline.get().takeIf { timeline.isSet() }

        preferences.savedFeeds.set(feeds.filterNot { it.id == feedId })
        val state = forget(feedId)
        return RemovedFeed(feed = feeds[index], index = index, timeline = removedTimeline, state = state)
    }

    suspend fun restoreFeed(removed: RemovedFeed) {
        val feeds = preferences.savedFeeds.get()
        if (feeds.any { it.id == removed.feed.id }) return
        preferences.savedFeeds.set(
            feeds.toMutableList().apply { add(removed.index.coerceAtMost(size), removed.feed) },
        )
        removed.timeline?.let { preferences.feedTimeline(removed.feed.id).set(it) }
        removed.state?.let { feedStates.restore(profileId(), removed.feed.id, it) }
    }

    fun reorderFeed(fromIndex: Int, toIndex: Int) {
        val feeds = preferences.savedFeeds.get().toMutableList()
        if (fromIndex !in feeds.indices || toIndex !in feeds.indices || fromIndex == toIndex) {
            return
        }

        val movedFeed = feeds.removeAt(fromIndex)
        feeds.add(toIndex, movedFeed)
        preferences.savedFeeds.set(feeds)
    }

    /** Shows [feedId] in its content mode's tab, here and on the person's other devices. */
    suspend fun selectFeed(feedId: String) {
        feedStates.select(profileId(), feedId, clock())
    }

    /** The feed's loaded items, this device's own; its "seen before" line is in [feedState]. */
    fun timeline(feedId: String): Flow<SourceFeedTimeline> {
        return preferences.feedTimeline(feedId).changes()
    }

    fun summaries(feedIds: List<String>): Flow<Map<String, SourceFeedSummary>> {
        if (feedIds.isEmpty()) return flowOf(emptyMap())
        val summaries = feedIds.map { id ->
            combine(timeline(id), feedState(id)) { timeline, state ->
                id to SourceFeedSummary(
                    refreshedAt = timeline.refreshedAt,
                    newItemCount = timeline.copy(newItems = state.newItems).newItemCount(),
                )
            }
        }
        return combine(summaries) { it.toMap() }.distinctUntilChanged()
    }

    fun timelineSnapshot(feedId: String): SourceFeedTimeline {
        return preferences.feedTimeline(feedId).get()
    }

    /** Saves the feed's loaded items, leaving out its [SourceFeedTimeline.newItems], which [saveNewItems] keeps. */
    fun saveTimeline(feedId: String, timeline: SourceFeedTimeline) {
        preferences.feedTimeline(feedId).set(timeline.copy(newItems = null))
    }

    suspend fun saveNewItems(feedId: String, newItems: SourceFeedNewItems?) {
        feedStates.saveNewItems(profileId(), feedId, newItems)
    }

    /** Forgets the feed's items and where the person was in it, as its preset now lists something else. */
    suspend fun clearTimeline(feedId: String) {
        preferences.feedTimeline(feedId).delete()
        feedStates.clearPlace(profileId(), feedId)
    }

    fun feedState(feedId: String): Flow<SourceFeedState> {
        val sourceId = sourceOf(feedId) ?: return flowOf(SourceFeedState())
        return feedStates.subscribe(profileId(), feedId, sourceId)
    }

    suspend fun feedStateSnapshot(feedId: String): SourceFeedState {
        val sourceId = sourceOf(feedId) ?: return SourceFeedState()
        return feedStates.get(profileId(), feedId, sourceId)
    }

    /**
     * Saves [item], the item at the top of the screen, with [index], how many items the feed holds above it, and how
     * far past the top it is scrolled.
     */
    suspend fun savePosition(feedId: String, item: FeedItemRef?, index: Int?, scrollOffset: Int) {
        feedStates.savePosition(profileId(), feedId, item, index, scrollOffset)
    }

    suspend fun markPositionMissed(feedId: String, key: FeedItemKey) {
        feedStates.markPositionMissed(profileId(), feedId, key)
    }

    private fun sourceOf(feedId: String): Long? = preferences.savedFeeds.get().firstOrNull { it.id == feedId }?.sourceId

    @IgnorableReturnValue
    private suspend fun forget(feedId: String): SourceFeedState? {
        preferences.feedTimeline(feedId).delete()
        return feedStates.remove(profileId(), feedId)
    }

    data class RemovedFeed(
        val feed: SourceFeed,
        val index: Int,
        val timeline: SourceFeedTimeline?,
        val state: SourceFeedState?,
    )

    data class State(
        val presets: List<SourceFeedPreset>,
        val feeds: List<SourceFeed>,
        val selectedFeedId: String?,
        val selectedVideoFeedId: String? = null,
    )
}

private fun SourceFeedPreset.feedBehaviorChanged(other: SourceFeedPreset): Boolean {
    return sourceId != other.sourceId ||
        listingMode != other.listingMode ||
        chronological != other.chronological ||
        query != other.query ||
        filters != other.filters ||
        sourceFeedId != other.sourceFeedId
}
