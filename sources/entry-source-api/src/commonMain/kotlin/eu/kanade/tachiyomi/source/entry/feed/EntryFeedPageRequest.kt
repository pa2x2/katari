package eu.kanade.tachiyomi.source.entry.feed

import dev.drewhamilton.poko.Poko
import eu.kanade.tachiyomi.source.entry.EntryFilterList

/** Which items of a feed a request asks for. */
enum class EntryFeedDirection {
    /** The newest items, as the feed opens. */
    NEWEST,

    /**
     * The items directly newer than the anchor: the oldest of those the host doesn't have, not the newest page.
     * Answering with anything above them would leave a hole in the host's timeline.
     */
    NEWER,

    /** The items directly older than the anchor. */
    OLDER,
}

/**
 * The key and cursor of an item the source returned, which a request continues from.
 *
 * The source may be asked to continue from any item it ever returned in the feed, however long ago, including after
 * an app restart or from another device.
 */
@Poko
class EntryFeedAnchor(
    val key: String,
    val cursor: String,
)

/**
 * One request for a page of [feedId].
 *
 * @property filters the feed's [EntryFeed.filters] with the user's values applied; empty for a feed without filters.
 * @property anchor the item to continue from: null for [EntryFeedDirection.NEWEST], set for the other directions.
 */
@Poko
class EntryFeedPageRequest(
    val feedId: String,
    val filters: EntryFilterList,
    val direction: EntryFeedDirection,
    val anchor: EntryFeedAnchor?,
) {
    init {
        require((direction == EntryFeedDirection.NEWEST) == (anchor == null)) {
            "$direction ${if (anchor == null) "requires" else "must not have"} an anchor"
        }
    }
}
