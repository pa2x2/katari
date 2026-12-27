package app.katari.sync.client.kind.feed

import app.katari.sync.records.payload.Stamped
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/** Where the person is in one of a profile's feeds, the feed saved under [feedId] in its saved feeds setting. */
@Serializable
data class FeedStatePayload(
    @ProtoNumber(1) val profileUuid: String,
    @ProtoNumber(2) val feedId: String,
    /** The item at the top of the screen; null before the feed showed any, or once its preset changed. */
    @ProtoNumber(3) val position: Stamped<FeedPosition?>,
    @ProtoNumber(4) val newItems: Stamped<FeedNewItemsLine?>,
    /** Epoch milliseconds the feed was last picked; the feed of a content mode picked last is the one shown. */
    @ProtoNumber(5) val selectedAt: Stamped<Long?>,
)

/**
 * The [item] at the top of the screen, and how many items the feed held above it on the device that moved there, null
 * when that isn't known: how deep into the feed another device looks for the item.
 */
@Serializable
data class FeedPosition(
    @ProtoNumber(1) val item: FeedItemName,
    @ProtoNumber(2) val index: Int? = null,
)

/**
 * An item of a feed: its URL in the feed's source and its type, as entries store them, and in a feed the source pages
 * itself the source's [key] for it.
 */
@Serializable
data class FeedItemName(
    @ProtoNumber(1) val url: String,
    @ProtoNumber(2) val type: String,
    @ProtoNumber(3) val key: String? = null,
)

/**
 * The feed's "seen before" line above [newFrom], whether the person has [viewed] the items above it since, and the
 * newest item they had reached then, where the next new items start.
 */
@Serializable
data class FeedNewItemsLine(
    @ProtoNumber(1) val newFrom: FeedItemName,
    @ProtoNumber(2) val viewed: Boolean = false,
    @ProtoNumber(3) val seenThrough: FeedItemName? = null,
)
