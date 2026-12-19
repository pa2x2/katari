package eu.kanade.tachiyomi.ui.browse.feed

import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.entry.interactions.catalogue.EntryCatalogueFeedItem
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.FilterStateNode
import eu.kanade.domain.source.model.applySnapshot
import eu.kanade.tachiyomi.source.entry.EntryFilterList
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedAnchor
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedAnchorLostException
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedDirection
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedPageRequest
import eu.kanade.tachiyomi.ui.browse.catalog.CatalogFilterLoader
import eu.kanade.tachiyomi.ui.browse.catalog.SourceFeedWithdrawnException
import eu.kanade.tachiyomi.ui.browse.feed.timeline.SourceFeedPage
import kotlinx.coroutines.CancellationException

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

    private val filterLoader = CatalogFilterLoader(catalogueFeature)
    private var filters: EntryFilterList? = null

    suspend fun page(direction: EntryFeedDirection, anchor: EntryFeedAnchor?): SourceFeedPage<FeedListItem> {
        val request = EntryFeedPageRequest(sourceFeedId, filters(), direction, anchor)
        val page = try {
            catalogueFeature.feedPage(sourceId, request)
        } catch (e: Exception) {
            if (e is CancellationException || e is EntryFeedAnchorLostException) throw e
            throw withdrawalOr(e)
        }
        return SourceFeedPage(
            items = page.items.map { entryItems.item(it.entry, it.ref(), it.chapters) },
            hasMore = page.hasMore,
            newest = page.items.firstOrNull()?.anchor(),
            oldest = page.items.lastOrNull()?.anchor(),
        )
    }

    // A source that stops offering the feed may fail any way when asked for it; it tells by no longer listing the feed
    private suspend fun withdrawalOr(error: Exception): Exception {
        filters = null
        return try {
            val _ = filters()
            error
        } catch (withdrawn: SourceFeedWithdrawnException) {
            withdrawn
        }
    }

    private suspend fun filters(): EntryFilterList {
        filters?.let { return it }
        return filterLoader.load(sourceId, sourceFeedId).applySnapshot(filterSnapshot).also { filters = it }
    }
}

private fun EntryCatalogueFeedItem.ref() = FeedItemRef(
    id = entry.id,
    type = entry.type,
    key = key,
    cursor = cursor,
    chapterIds = chapters.map { it.id },
    publishedAt = publishedAt,
)

private fun EntryCatalogueFeedItem.anchor() = EntryFeedAnchor(key, cursor)
