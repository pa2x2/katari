package eu.kanade.tachiyomi.source.entry.feed

import dev.drewhamilton.poko.Poko
import eu.kanade.tachiyomi.source.entry.EntryFilterList

/**
 * A feed a source offers.
 *
 * @property id identifies the feed within the source for as long as the source offers it; the host saves the feeds the
 * user added by it.
 * @property name shown as the feed's name in the source's own words.
 * @property filters what the user can narrow the feed by, set to the feed's defaults; empty for a feed that can't be
 * narrowed. The host saves the user's values and applies them to a fresh list from [EntryFeedSource.getFeeds] for each
 * request, so build a new list on every call.
 */
@Poko
class EntryFeed(
    val id: String,
    val name: String,
    val filters: EntryFilterList = EntryFilterList(),
) {
    init {
        require(id.isNotEmpty()) { "id must not be empty" }
        require(name.isNotBlank()) { "name must not be blank" }
    }
}
