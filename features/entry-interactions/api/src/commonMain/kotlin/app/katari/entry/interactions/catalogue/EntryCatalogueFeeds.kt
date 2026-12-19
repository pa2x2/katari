package app.katari.entry.interactions.catalogue

import eu.kanade.tachiyomi.source.entry.feed.EntryFeed
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedItem
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedPage
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

sealed interface EntryCatalogueFeedsResult {
    /** The feeds the source offers now; their filters are detached copies the host may change freely. */
    data class Available(val feeds: List<EntryFeed>) : EntryCatalogueFeedsResult

    data class Unavailable(val reason: EntryCatalogueUnavailableReason) : EntryCatalogueFeedsResult

    data class Failed(val cause: Throwable) : EntryCatalogueFeedsResult
}

/** A page of a source's feed, with its entries and release chapters saved here; see [EntryFeedPage]. */
data class EntryCatalogueFeedPage(
    val items: List<EntryCatalogueFeedItem>,
    val hasMore: Boolean,
)

/** One item of a source's feed; see [EntryFeedItem]. */
data class EntryCatalogueFeedItem(
    val key: String,
    val cursor: String,
    val entry: Entry,
    val chapters: List<EntryChapter>,
    val publishedAt: Long?,
)
