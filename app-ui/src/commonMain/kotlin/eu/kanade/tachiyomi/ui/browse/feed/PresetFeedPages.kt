package eu.kanade.tachiyomi.ui.browse.feed

import eu.kanade.domain.source.model.SourceFeedPreset
import eu.kanade.domain.source.model.toListing
import eu.kanade.domain.source.service.BrowseFeedService
import eu.kanade.tachiyomi.ui.browse.BrowseGraph
import eu.kanade.tachiyomi.ui.browse.feed.timeline.FeedPages
import eu.kanade.tachiyomi.ui.browse.feed.timeline.ListingFeedPages
import eu.kanade.tachiyomi.ui.browse.feed.timeline.SourceFeedPages

/** How the feed [feedId] showing [preset] loads its pages: from a feed its source offers, or from its catalogue. */
internal fun feedPages(
    graph: BrowseGraph,
    feedId: String,
    preset: SourceFeedPreset,
    browseFeedService: BrowseFeedService,
    items: FeedEntryItems,
): FeedPages<FeedListItem> {
    val sourceFeedId = preset.sourceFeedId
    if (sourceFeedId != null) {
        val loader = graph.sourceFeedLoaderFactory.create(preset.sourceId, sourceFeedId, preset.filters, items)
        return SourceFeedPages(load = loader::page)
    }
    return ListingFeedPages(
        feedId = feedId,
        initialFilterSnapshot = preset.filters,
        chronological = preset.chronological,
        browseFeedService = browseFeedService,
        listing = graph.catalogFeedListingFactory.create(
            sourceId = preset.sourceId,
            listingQuery = preset.toListing().requestQuery,
            initialFilterSnapshot = preset.filters,
        ),
    )
}
