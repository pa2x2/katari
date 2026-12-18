package tachiyomi.data.source.feed

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.source.feed.FeedItemKey
import eu.kanade.domain.source.feed.FeedStateItem
import eu.kanade.domain.source.feed.FeedStateRepository
import eu.kanade.domain.source.feed.SourceFeedState
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.SourceFeedNewItems
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import tachiyomi.data.DatabaseHandler
import tachiyomi.data.Feed_states

@Inject
@SingleIn(AppScope::class)
class FeedStateRepositoryImpl(
    private val handler: DatabaseHandler,
) : FeedStateRepository {

    // The query also reads entries, so every write to them runs it again; only a change of the state goes on.
    override fun subscribe(profileId: Long, feedId: String, sourceId: Long): Flow<SourceFeedState> {
        return handler.subscribeToOneOrNull {
            feed_statesQueries.getState(sourceId = sourceId, profileId = profileId, feedId = feedId, mapper = toState)
        }
            .map { it ?: SourceFeedState() }
            .distinctUntilChanged()
    }

    override suspend fun get(profileId: Long, feedId: String, sourceId: Long): SourceFeedState {
        return handler.awaitOneOrNull {
            feed_statesQueries.getState(sourceId = sourceId, profileId = profileId, feedId = feedId, mapper = toState)
        } ?: SourceFeedState()
    }

    override fun subscribeSelections(profileId: Long): Flow<Map<String, Long>> {
        return handler.subscribeToList { feed_statesQueries.getSelections(profileId) }
            .map { rows -> rows.associate { it.feed_id to it.selected_at } }
            .distinctUntilChanged()
    }

    override suspend fun savePosition(
        profileId: Long,
        feedId: String,
        item: FeedItemRef?,
        index: Int?,
        scrollOffset: Int,
    ) {
        handler.await {
            feed_statesQueries.savePosition(profileId, feedId, item?.id, index?.toLong(), scrollOffset.toLong())
        }
    }

    override suspend fun saveNewItems(profileId: Long, feedId: String, newItems: SourceFeedNewItems?) {
        handler.await {
            feed_statesQueries.saveNewItems(
                profileId = profileId,
                feedId = feedId,
                newFromEntryId = newItems?.firstSeen?.id,
                viewed = newItems?.viewed ?: false,
                seenThroughEntryId = newItems?.seenThrough?.id,
            )
        }
    }

    override suspend fun select(profileId: Long, feedId: String, at: Long) {
        handler.await { feed_statesQueries.select(profileId, feedId, at) }
    }

    override suspend fun markPositionMissed(profileId: Long, feedId: String, key: FeedItemKey) {
        handler.await { feed_statesQueries.markPositionMissed(profileId, feedId, key.url, key.type.stored()) }
    }

    override suspend fun clearPlace(profileId: Long, feedId: String) {
        handler.await { feed_statesQueries.clearPlace(profileId, feedId) }
    }

    override suspend fun remove(profileId: Long, feedId: String): SourceFeedState? {
        return handler.await(inTransaction = true) {
            val stored = feed_statesQueries.getStoredState(profileId, feedId).awaitAsOneOrNull()
            feed_statesQueries.delete(profileId, feedId)
            stored?.let {
                SourceFeedState(
                    position = item(it.position_url, it.position_type, null),
                    positionIndex = it.position_index?.toInt(),
                    scrollOffset = it.position_offset.toInt(),
                    newFrom = item(it.new_from_url, it.new_from_type, null),
                    newViewed = it.new_viewed,
                    seenThrough = item(it.seen_through_url, it.seen_through_type, null),
                    selectedAt = it.selected_at,
                    positionMissed = missed(
                        it.position_url,
                        it.position_type,
                        it.missed_position_url,
                        it.missed_position_type,
                    ),
                )
            }
        }
    }

    override suspend fun restore(profileId: Long, feedId: String, state: SourceFeedState) {
        handler.await {
            feed_statesQueries.restore(
                Feed_states(
                    profile_id = profileId,
                    feed_id = feedId,
                    position_url = state.position?.key?.url,
                    position_type = state.position?.key?.type?.stored(),
                    position_index = state.positionIndex?.toLong(),
                    position_offset = state.scrollOffset.toLong(),
                    new_from_url = state.newFrom?.key?.url,
                    new_from_type = state.newFrom?.key?.type?.stored(),
                    new_viewed = state.newViewed,
                    seen_through_url = state.seenThrough?.key?.url,
                    seen_through_type = state.seenThrough?.key?.type?.stored(),
                    selected_at = state.selectedAt,
                    missed_position_url = state.position?.key?.url?.takeIf { state.positionMissed },
                    missed_position_type = state.position?.key?.type?.stored()?.takeIf { state.positionMissed },
                ),
            )
        }
    }

    private val toState: (
        Long,
        String,
        String?,
        String?,
        Long?,
        Long,
        String?,
        String?,
        Boolean,
        String?,
        String?,
        Long?,
        String?,
        String?,
        Long?,
        Long?,
        Long?,
    ) -> SourceFeedState = {
            _,
            _,
            positionUrl,
            positionType,
            positionIndex,
            positionOffset,
            newFromUrl,
            newFromType,
            newViewed,
            seenThroughUrl,
            seenThroughType,
            selectedAt,
            missedPositionUrl,
            missedPositionType,
            positionEntryId,
            newFromEntryId,
            seenThroughEntryId,
        ->
        SourceFeedState(
            position = item(positionUrl, positionType, positionEntryId),
            positionIndex = positionIndex?.toInt(),
            scrollOffset = positionOffset.toInt(),
            newFrom = item(newFromUrl, newFromType, newFromEntryId),
            newViewed = newViewed,
            seenThrough = item(seenThroughUrl, seenThroughType, seenThroughEntryId),
            selectedAt = selectedAt,
            positionMissed = missed(positionUrl, positionType, missedPositionUrl, missedPositionType),
        )
    }

    private fun missed(positionUrl: String?, positionType: String?, missedUrl: String?, missedType: String?): Boolean {
        return positionUrl != null && positionUrl == missedUrl && positionType == missedType
    }

    private fun item(url: String?, type: String?, entryId: Long?): FeedStateItem? {
        if (url == null || type == null) return null
        val entryType = EntryType.valueOf(type.uppercase())
        return FeedStateItem(FeedItemKey(url, entryType), entryId?.let { FeedItemRef(it, entryType) })
    }

    // As entries store their type
    private fun EntryType.stored(): String = name.lowercase()
}
