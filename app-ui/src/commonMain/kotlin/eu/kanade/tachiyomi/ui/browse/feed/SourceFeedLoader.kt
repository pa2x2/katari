package eu.kanade.tachiyomi.ui.browse.feed

import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.entry.interactions.catalogue.EntryCatalogueFeedItem
import app.katari.entry.interactions.catalogue.EntryCatalogueFeedsResult
import app.katari.entry.interactions.catalogue.EntryCatalogueUnavailableException
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.FilterStateNode
import eu.kanade.domain.source.model.applySnapshot
import eu.kanade.tachiyomi.source.entry.EntryFilterList
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedAnchor
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedDirection
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedPageRequest
import eu.kanade.tachiyomi.ui.browse.feed.timeline.SourceFeedPage

/** Loads pages of [sourceFeedId], a feed [sourceId] offers, with [filterSnapshot] applied to its filters. */
@AssistedInject
class SourceFeedLoader(
    @Assisted private val sourceId: Long,
    @Assisted private val sourceFeedId: String,
    @Assisted private val filterSnapshot: List<FilterStateNode>,
    @Assisted private val entryItems: FeedEntryItems,
    private val catalogueFeature: EntryCatalogueFeature,
) {

    @AssistedFactory
    fun interface Factory {
        fun create(
            sourceId: Long,
            sourceFeedId: String,
            filterSnapshot: List<FilterStateNode>,
            entryItems: FeedEntryItems,
        ): SourceFeedLoader
    }

    private var filters: EntryFilterList? = null

    suspend fun page(direction: EntryFeedDirection, anchor: EntryFeedAnchor?): SourceFeedPage<FeedListItem> {
        val page = catalogueFeature.feedPage(sourceId, EntryFeedPageRequest(sourceFeedId, filters(), direction, anchor))
        return SourceFeedPage(
            items = page.items.map { entryItems.item(it.entry, it.ref(), it.chapters) },
            hasMore = page.hasMore,
            newest = page.items.firstOrNull()?.anchor(),
            oldest = page.items.lastOrNull()?.anchor(),
        )
    }

    private suspend fun filters(): EntryFilterList {
        filters?.let { return it }
        val feed = when (val result = catalogueFeature.feeds(sourceId)) {
            is EntryCatalogueFeedsResult.Available -> result.feeds.firstOrNull { it.id == sourceFeedId }
                ?: throw SourceFeedWithdrawnException(sourceId, sourceFeedId)
            is EntryCatalogueFeedsResult.Unavailable -> throw EntryCatalogueUnavailableException(
                sourceId,
                result.reason,
            )
            is EntryCatalogueFeedsResult.Failed -> throw result.cause
        }
        return feed.filters.applySnapshot(filterSnapshot).also { filters = it }
    }
}

/** The source no longer offers the feed [sourceFeedId]. */
class SourceFeedWithdrawnException(val sourceId: Long, val sourceFeedId: String) :
    Exception("Source $sourceId no longer offers the feed $sourceFeedId")

private fun EntryCatalogueFeedItem.ref() = FeedItemRef(
    id = entry.id,
    type = entry.type,
    key = key,
    cursor = cursor,
    chapterIds = chapters.map { it.id },
    publishedAt = publishedAt,
)

private fun EntryCatalogueFeedItem.anchor() = EntryFeedAnchor(key, cursor)
