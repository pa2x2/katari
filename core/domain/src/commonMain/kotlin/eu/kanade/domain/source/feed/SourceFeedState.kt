package eu.kanade.domain.source.feed

import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.SourceFeedNewItems
import eu.kanade.tachiyomi.source.entry.EntryType

/**
 * An item of a feed as every device names it: by its entry's URL in the feed's source and its type, and in a feed the
 * source pages itself by the source's [key] for it.
 */
data class FeedItemKey(val url: String, val type: EntryType, val key: String? = null)

/** An item a feed's state names, and the entry that holds it here; [ref] is null until this device loads the item. */
data class FeedStateItem(val key: FeedItemKey, val ref: FeedItemRef?)

/**
 * Where the person is in one feed, as sync carries it between their devices: the item at the top of the screen, the
 * "seen before" line, and when the feed was last picked. [scrollOffset] and [positionMissed] are this device's own.
 */
data class SourceFeedState(
    val position: FeedStateItem? = null,
    /**
     * How many items the feed held above [position] on the device that moved there, null when that isn't known: how
     * deep into the feed this device looks for it.
     */
    val positionIndex: Int? = null,
    val scrollOffset: Int = 0,
    val newFrom: FeedStateItem? = null,
    val newViewed: Boolean = false,
    val seenThrough: FeedStateItem? = null,
    /** Epoch milliseconds the feed was last picked, on any device; null if it never was. */
    val selectedAt: Long? = null,
    /** This device loaded the feed as deep as [position] could be and didn't find it, so it doesn't look again. */
    val positionMissed: Boolean = false,
) {
    /** The line this device can draw; null while its item isn't loaded here. */
    val newItems: SourceFeedNewItems?
        get() = newFrom?.ref?.let { SourceFeedNewItems(it, newViewed, seenThrough?.ref) }
}
