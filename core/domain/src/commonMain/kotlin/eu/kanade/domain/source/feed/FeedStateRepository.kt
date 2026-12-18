package eu.kanade.domain.source.feed

import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.SourceFeedNewItems
import kotlinx.coroutines.flow.Flow

/** Each feed's [SourceFeedState], by profile. Items are written as the local entries that hold them. */
interface FeedStateRepository {
    /** The state of the feed [feedId], whose items are entries of the source [sourceId]. */
    fun subscribe(profileId: Long, feedId: String, sourceId: Long): Flow<SourceFeedState>

    suspend fun get(profileId: Long, feedId: String, sourceId: Long): SourceFeedState

    /** When each feed that was ever picked was last picked, by feed ID. */
    fun subscribeSelections(profileId: Long): Flow<Map<String, Long>>

    /** Saves [item], the item at the top of the screen, with [index], how many items the feed holds above it. */
    suspend fun savePosition(profileId: Long, feedId: String, item: FeedItemRef?, index: Int?, scrollOffset: Int)

    suspend fun saveNewItems(profileId: Long, feedId: String, newItems: SourceFeedNewItems?)

    suspend fun select(profileId: Long, feedId: String, at: Long)

    /** Marks [key] as [SourceFeedState.positionMissed], if the feed's position is still there. */
    suspend fun markPositionMissed(profileId: Long, feedId: String, key: FeedItemKey)

    /** Forgets where the person was in the feed, which now lists something else; when it was picked stays. */
    suspend fun clearPlace(profileId: Long, feedId: String)

    /** Removes the feed's state, returning it as stored for [restore]; null when it had none. */
    suspend fun remove(profileId: Long, feedId: String): SourceFeedState?

    suspend fun restore(profileId: Long, feedId: String, state: SourceFeedState)
}
