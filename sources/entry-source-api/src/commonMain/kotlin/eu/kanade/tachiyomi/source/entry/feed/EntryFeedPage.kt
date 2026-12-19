package eu.kanade.tachiyomi.source.entry.feed

import dev.drewhamilton.poko.Poko

/**
 * One page of a feed, newest item first, whatever the direction it was asked in.
 *
 * @property hasMore whether more items lie in the direction asked: older ones after [EntryFeedDirection.NEWEST] or
 * [EntryFeedDirection.OLDER], newer ones after [EntryFeedDirection.NEWER]. False after [EntryFeedDirection.NEWER]
 * means the host has caught up with the feed. A page may be empty only when it is false.
 */
@Poko
class EntryFeedPage(
    val items: List<EntryFeedItem>,
    val hasMore: Boolean,
) {
    init {
        require(items.isNotEmpty() || !hasMore) { "an empty page must not have more items after it" }
    }
}
