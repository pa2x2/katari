package app.katari.sync.client.kind.feed

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.apply.idOr
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.capture.CaptureTrigger.Event
import app.katari.sync.client.capture.CaptureTrigger.Field
import app.katari.sync.client.capture.CaptureTrigger.Owner
import app.katari.sync.client.identity.RecordKeys
import app.katari.sync.client.kind.profile.ProfileKind
import app.katari.sync.client.merge.latest
import app.katari.sync.client.part.ChoiceSet
import app.katari.sync.client.payload.Stamped
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.RecordRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.client.setting.scope.MenuSettings
import app.katari.sync.client.setting.scope.PreferenceScopes

/**
 * Feed states, keyed by profile uuid and feed ID. Local ref: `[feed_states.profile_id, feed_states.feed_id]`. Removing
 * a feed deletes the record. The scroll offset within the position's item is each device's own and isn't captured, and
 * the position's index goes with its item: items loading above it don't move the reader anywhere.
 *
 * Items are named by URL and type within the feed's source rather than as entry records: a feed shows many entries
 * outside the library, which never need to sync, and a device finds the item once it loads the feed.
 */
object FeedStateKind : SyncedKind<FeedStatePayload>("feed.state", 1, FeedStatePayload.serializer(), Absence.TOMBSTONE) {
    override fun profileOf(payload: FeedStatePayload) = payload.profileUuid

    // A feed's state means nothing where the feeds themselves stay on each device.
    override fun syncsOn(choices: ChoiceSet, payload: FeedStatePayload): Boolean =
        choices.syncs(PreferenceScopes.areaOf(MenuSettings.SAVED_FEEDS)) && choices.syncs(MenuSettings.SAVED_FEEDS)

    override val capture = listOf(
        CaptureTrigger("feed_states", Event.INSERT, listOf("NEW.profile_id", "NEW.feed_id")),
        CaptureTrigger(
            "feed_states",
            Event.UPDATE,
            listOf("NEW.profile_id", "NEW.feed_id"),
            fields = listOf(
                Field(3, "position_url", "position_type", "position_key"),
                Field(
                    4,
                    "new_from_url",
                    "new_from_type",
                    "new_from_key",
                    "new_viewed",
                    "seen_through_url",
                    "seen_through_type",
                    "seen_through_key",
                ),
                Field(5, "selected_at"),
            ),
        ),
        CaptureTrigger(
            "feed_states",
            Event.DELETE,
            listOf("OLD.profile_id", "OLD.feed_id"),
            owners = listOf(Owner.profile()),
        ),
    )

    fun ref(profileId: Long, feedId: String): LocalRef = LocalRef.of(profileId, feedId)

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<FeedStatePayload> {
        val row = reads.database.sync_local_rowsQueries.feedStateRow(ref.long(0), ref.text(1)).awaitAsOneOrNull()
            ?: return LocalRead.Missing
        val profileUuid = reads.profileUuid(row.profile_id) ?: return LocalRead.Missing
        return LocalRead.Found(
            key = RecordKeys.derive(name, profileUuid, row.feed_id),
            parents = listOf(RecordRef(ProfileKind, ProfileKind.ref(profileUuid))),
        ) { previous, stamps ->
            FeedStatePayload(
                profileUuid = profileUuid,
                feedId = row.feed_id,
                position = stamps.field(
                    3,
                    item(row.position_url, row.position_type, row.position_key)
                        ?.let { FeedPosition(it, row.position_index?.toInt()) },
                    previous?.position,
                ),
                newItems = stamps.field(
                    4,
                    item(row.new_from_url, row.new_from_type, row.new_from_key)?.let { newFrom ->
                        FeedNewItemsLine(
                            newFrom = newFrom,
                            viewed = row.new_viewed,
                            seenThrough = item(row.seen_through_url, row.seen_through_type, row.seen_through_key),
                        )
                    },
                    previous?.newItems,
                ),
                selectedAt = stamps.field(5, row.selected_at, previous?.selectedAt),
            )
        }
    }

    override fun merge(local: FeedStatePayload, incoming: FeedStatePayload) = local.copy(
        position = latest(local.position, incoming.position),
        newItems = latest(local.newItems, incoming.newItems),
        selectedAt = latest(local.selectedAt, incoming.selectedAt),
    )

    override suspend fun apply(writes: LocalWrites, key: String, payload: FeedStatePayload): ApplyOutcome {
        val profileId = writes.profileId(payload.profileUuid).idOr { return it }
        val newItems = payload.newItems.value
        writes.database.sync_applyQueries.upsertFeedState(
            profileId = profileId,
            feedId = payload.feedId,
            positionUrl = payload.position.value?.item?.url,
            positionType = payload.position.value?.item?.type,
            positionKey = payload.position.value?.item?.key,
            positionIndex = payload.position.value?.index?.toLong(),
            newFromUrl = newItems?.newFrom?.url,
            newFromType = newItems?.newFrom?.type,
            newFromKey = newItems?.newFrom?.key,
            newViewed = newItems?.viewed ?: false,
            seenThroughUrl = newItems?.seenThrough?.url,
            seenThroughType = newItems?.seenThrough?.type,
            seenThroughKey = newItems?.seenThrough?.key,
            selectedAt = payload.selectedAt.value,
        )
        return ApplyOutcome.Applied(ref(profileId, payload.feedId))
    }

    override suspend fun applyDeletion(writes: LocalWrites, key: String, ref: LocalRef?): ApplyOutcome {
        ref?.let { writes.database.sync_applyQueries.deleteFeedState(it.long(0), it.text(1)) }
        return ApplyOutcome.Applied(null)
    }

    private fun item(url: String?, type: String?, key: String?): FeedItemName? =
        if (url != null && type != null) FeedItemName(url, type, key) else null
}
