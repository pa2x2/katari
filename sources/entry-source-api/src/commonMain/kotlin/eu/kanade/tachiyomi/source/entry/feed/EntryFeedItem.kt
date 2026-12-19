package eu.kanade.tachiyomi.source.entry.feed

import dev.drewhamilton.poko.Poko
import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.entry.SEntryChapter

/**
 * One item of a feed: an entry, or a release of some of its chapters.
 *
 * @property key identifies the item within the feed. The host treats two items with the same key as one, so a feed that
 * lists the same entry again later as news gives that item a new key.
 * @property cursor whatever the source needs to continue the feed from this item, such as the site's id for it, a time
 * or a page token. The host stores it with the item and hands it back unread in [EntryFeedAnchor].
 * @property chapters the chapters a release is about, newest first; empty when the item is the entry itself. The
 * host saves them with the entry, matching them by [SEntryChapter.url] when the entry's chapters are fetched.
 * @property publishedAt when the item appeared on the site, in Unix epoch milliseconds, when known. Shown with the
 * item; the order of items is the page's.
 */
@Poko
class EntryFeedItem(
    val key: String,
    val cursor: String,
    val entry: SEntry,
    val chapters: List<SEntryChapter> = emptyList(),
    val publishedAt: Long? = null,
) {
    init {
        require(key.isNotEmpty()) { "key must not be empty" }
        require(key.length <= MAX_KEY_LENGTH) { "key must not exceed $MAX_KEY_LENGTH characters" }
        require(cursor.isNotEmpty()) { "cursor must not be empty" }
        require(cursor.length <= MAX_CURSOR_LENGTH) { "cursor must not exceed $MAX_CURSOR_LENGTH characters" }
    }

    companion object {
        const val MAX_KEY_LENGTH = 1_024
        const val MAX_CURSOR_LENGTH = 1_024
    }
}
