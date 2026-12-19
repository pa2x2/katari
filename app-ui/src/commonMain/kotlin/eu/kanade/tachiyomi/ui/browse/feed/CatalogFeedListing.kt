package eu.kanade.tachiyomi.ui.browse.feed

import androidx.paging.PagingSource
import androidx.paging.PagingState
import app.katari.entry.interactions.catalogue.EntryCatalogueBrowseRequest
import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.entry.interactions.catalogue.EntryCatalogueNoResultsException
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.FilterStateNode
import eu.kanade.domain.source.model.applySnapshot
import eu.kanade.domain.source.model.catalogueListing
import eu.kanade.tachiyomi.source.entry.EntryFilterList
import eu.kanade.tachiyomi.ui.browse.catalog.CatalogFilterLoader
import eu.kanade.tachiyomi.ui.browse.feed.timeline.FeedListing
import tachiyomi.domain.source.model.CatalogListItem

/** A feed's catalogue listing: [listingQuery] of [sourceId]'s catalogue with [initialFilterSnapshot] applied. */
@AssistedInject
class CatalogFeedListing(
    @Assisted private val sourceId: Long,
    @Assisted private val listingQuery: String?,
    @Assisted private val initialFilterSnapshot: List<FilterStateNode>,
    private val catalogueFeature: EntryCatalogueFeature,
) : FeedListing<FeedListItem> {

    @AssistedFactory
    fun interface Factory {
        fun create(
            sourceId: Long,
            listingQuery: String?,
            initialFilterSnapshot: List<FilterStateNode>,
        ): CatalogFeedListing
    }

    private val filterLoader = CatalogFilterLoader(catalogueFeature)

    override suspend fun resolveFilters(): EntryFilterList {
        return filterLoader.load(sourceId).applySnapshot(initialFilterSnapshot)
    }

    override fun createPagingSource(filters: EntryFilterList): PagingSource<Long, FeedListItem> {
        return FeedListItemPagingSource(
            catalogueFeature.paging(
                EntryCatalogueBrowseRequest(
                    sourceId = sourceId,
                    listing = catalogueListing(listingQuery.orEmpty(), filters),
                ),
            ),
        )
    }

    override fun isEndOfListing(error: Throwable): Boolean {
        return error is EntryCatalogueNoResultsException
    }
}

/** A catalogue page's entries as the items of a feed made from it. */
private class FeedListItemPagingSource(
    private val catalogue: PagingSource<Long, CatalogListItem>,
) : PagingSource<Long, FeedListItem>() {

    override suspend fun load(params: LoadParams<Long>): LoadResult<Long, FeedListItem> {
        return when (val result = catalogue.load(params)) {
            is LoadResult.Page -> LoadResult.Page(
                data = result.data.map { FeedListItem(FeedItemRef(it.id, it.entryType), it) },
                prevKey = result.prevKey,
                nextKey = result.nextKey,
            )
            is LoadResult.Error -> LoadResult.Error(result.throwable)
            is LoadResult.Invalid -> LoadResult.Invalid()
        }
    }

    override fun getRefreshKey(state: PagingState<Long, FeedListItem>): Long? = null
}
