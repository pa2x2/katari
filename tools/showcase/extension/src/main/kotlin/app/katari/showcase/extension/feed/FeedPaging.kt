package app.katari.showcase.extension.feed

import eu.kanade.tachiyomi.source.entry.feed.EntryFeedAnchorLostException
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedDirection
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedItem
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedPage
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedPageRequest

/**
 * The page [request] asks for out of a whole feed, [items] newest first. Pages are small so the app pages through even
 * the showcase's short feeds; an anchor is found by its key, as a site would look up the item it names.
 */
internal fun feedPage(items: List<EntryFeedItem>, request: EntryFeedPageRequest): EntryFeedPage {
    val anchor = request.anchor
    if (anchor == null) return EntryFeedPage(items.take(PAGE_SIZE), hasMore = items.size > PAGE_SIZE)
    val index = items.indexOfFirst { it.key == anchor.key }
    if (index < 0) throw EntryFeedAnchorLostException("The feed no longer lists ${anchor.key}")
    return when (request.direction) {
        EntryFeedDirection.OLDER -> {
            val older = items.drop(index + 1)
            EntryFeedPage(older.take(PAGE_SIZE), hasMore = older.size > PAGE_SIZE)
        }
        EntryFeedDirection.NEWER -> {
            val newer = items.take(index)
            EntryFeedPage(newer.takeLast(PAGE_SIZE), hasMore = newer.size > PAGE_SIZE)
        }
        EntryFeedDirection.NEWEST -> error("A request for the newest items has no anchor")
    }
}

private const val PAGE_SIZE = 3
