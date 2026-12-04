package app.katari.sync.client.kind.feed

import app.katari.sync.client.payload.Stamped
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/** Where the person is in one of a profile's feeds, the feed saved under [feedId] in its saved feeds setting. */
@Serializable
data class FeedStatePayload(
    @ProtoNumber(1) val profileUuid: String,
    @ProtoNumber(2) val feedId: String,
    /** The item at the top of the screen; null before the feed showed any, or once its preset changed. */
    @ProtoNumber(3) val position: Stamped<FeedItemName?>,
    @ProtoNumber(4) val newItems: Stamped<FeedNewItemsLine?>,
    /** Epoch milliseconds the feed was last picked; the feed of a content mode picked last is the one shown. */
    @ProtoNumber(5) val selectedAt: Stamped<Long?>,
)

/** An item of a feed: its URL in the feed's source and its type, as entries store them. */
@Serializable
data class FeedItemName(
    @ProtoNumber(1) val url: String,
    @ProtoNumber(2) val type: String,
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
