package eu.kanade.tachiyomi.source.entry.feed

import eu.kanade.tachiyomi.source.entry.SignInRequiredException
import eu.kanade.tachiyomi.source.entry.UnifiedSource

/**
 * Optional capability for sources that offer feeds of their own, such as the service's latest chapters or the user's
 * follows, and page through them by item rather than by page number.
 *
 * The host keeps a feed's items as one unbroken timeline. It loads the newest page once, then only ever asks for the
 * items directly newer or older than one it holds ([EntryFeedPageRequest]), so it never has to guess where a page joins
 * what it already shows.
 */
interface EntryFeedSource : UnifiedSource {

    /**
     * Returns the feeds the source offers, in the order it lists them. The host calls it whenever it lists or checks
     * feeds, so the list may change between calls; a feed whose [EntryFeed.id] is gone shows as no longer offered.
     *
     * List a feed that needs the user's account even while they're signed out, and throw [SignInRequiredException]
     * from [getFeedPage] instead, so the host can ask them to sign in rather than drop the feed.
     */
    suspend fun getFeeds(): List<EntryFeed>

    /**
     * Returns the page of the feed that [request] asks for.
     *
     * Throw [EntryFeedAnchorLostException] when the service no longer has [EntryFeedPageRequest.anchor]; the host asks
     * again from an older item it holds.
     */
    suspend fun getFeedPage(request: EntryFeedPageRequest): EntryFeedPage
}
