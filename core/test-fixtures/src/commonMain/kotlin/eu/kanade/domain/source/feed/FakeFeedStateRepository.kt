package eu.kanade.domain.source.feed

import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.SourceFeedNewItems
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Feed states in memory, for a device that stores every item a test names: an entry's URL is its ID. [moveElsewhere]
 * stores a position as sync does when another device moved the feed.
 */
class FakeFeedStateRepository : FeedStateRepository {
    private val states = MutableStateFlow<Map<Pair<Long, String>, SourceFeedState>>(emptyMap())

    override fun subscribe(profileId: Long, feedId: String, sourceId: Long): Flow<SourceFeedState> {
        return states.map { it[profileId to feedId] ?: SourceFeedState() }.distinctUntilChanged()
    }

    override suspend fun get(profileId: Long, feedId: String, sourceId: Long): SourceFeedState {
        return states.value[profileId to feedId] ?: SourceFeedState()
    }

    override fun subscribeSelections(profileId: Long): Flow<Map<String, Long>> {
        return states.map { all ->
            all.mapNotNull { (key, state) ->
                state.selectedAt?.takeIf { key.first == profileId }?.let { key.second to it }
            }.toMap()
        }.distinctUntilChanged()
    }

    override suspend fun savePosition(
        profileId: Long,
        feedId: String,
        item: FeedItemRef?,
        index: Int?,
        scrollOffset: Int,
    ) {
        edit(profileId, feedId) {
            it.copy(position = item?.stored(), positionIndex = index, scrollOffset = scrollOffset)
        }
    }

    override suspend fun saveNewItems(profileId: Long, feedId: String, newItems: SourceFeedNewItems?) {
        edit(profileId, feedId) {
            it.copy(
                newFrom = newItems?.firstSeen?.stored(),
                newViewed = newItems?.viewed ?: false,
                seenThrough = newItems?.seenThrough?.stored(),
            )
        }
    }

    override suspend fun select(profileId: Long, feedId: String, at: Long) {
        edit(profileId, feedId) { it.copy(selectedAt = at) }
    }

    override suspend fun markPositionMissed(profileId: Long, feedId: String, key: FeedItemKey) {
        states.update { all ->
            val state = all[profileId to feedId]?.takeIf { it.position?.key == key } ?: return@update all
            all + ((profileId to feedId) to state.copy(positionMissed = true))
        }
    }

    override suspend fun clearPlace(profileId: Long, feedId: String) {
        edit(profileId, feedId) { SourceFeedState(selectedAt = it.selectedAt) }
    }

    override suspend fun remove(profileId: Long, feedId: String): SourceFeedState? {
        val removed = states.value[profileId to feedId]
        states.update { it - (profileId to feedId) }
        return removed
    }

    override suspend fun restore(profileId: Long, feedId: String, state: SourceFeedState) {
        states.update { it + ((profileId to feedId) to state) }
    }

    fun moveElsewhere(profileId: Long, feedId: String, item: FeedItemRef, index: Int?) {
        edit(profileId, feedId) { it.copy(position = item.stored(), positionIndex = index, scrollOffset = 0) }
    }

    // A missed position stays missed only while the position stays there.
    private fun edit(profileId: Long, feedId: String, change: (SourceFeedState) -> SourceFeedState) {
        states.update {
            val old = it[profileId to feedId] ?: SourceFeedState()
            val new = change(old)
            it +
                (
                    (profileId to feedId) to
                        new.copy(positionMissed = old.positionMissed && new.position?.key == old.position?.key)
                    )
        }
    }

    private fun FeedItemRef.stored() = FeedStateItem(FeedItemKey(id.toString(), type, key), FeedItemRef(id, type, key))
}
