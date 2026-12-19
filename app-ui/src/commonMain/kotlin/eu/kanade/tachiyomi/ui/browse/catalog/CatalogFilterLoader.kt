package eu.kanade.tachiyomi.ui.browse.catalog

import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.entry.interactions.catalogue.EntryCatalogueFeedsResult
import app.katari.entry.interactions.catalogue.EntryCatalogueFiltersResult
import app.katari.entry.interactions.catalogue.EntryCatalogueUnavailableException
import eu.kanade.tachiyomi.source.entry.EntryFilterList

/** Loads the filter lists of a source's catalogue, or of one of the feeds it offers. */
class CatalogFilterLoader(
    private val catalogueFeature: EntryCatalogueFeature,
) {

    /** The current filters of [sourceId]'s catalogue, or with [sourceFeedId] those of that feed it offers. */
    suspend fun load(sourceId: Long, sourceFeedId: String? = null): EntryFilterList {
        if (sourceFeedId != null) return loadFeedFilters(sourceId, sourceFeedId)
        return when (val result = catalogueFeature.filters(sourceId)) {
            is EntryCatalogueFiltersResult.Available -> result.filters
            is EntryCatalogueFiltersResult.Unavailable -> EntryFilterList()
            is EntryCatalogueFiltersResult.Failed -> throw result.cause
        }
    }

    private suspend fun loadFeedFilters(sourceId: Long, sourceFeedId: String): EntryFilterList {
        val feed = when (val result = catalogueFeature.feeds(sourceId)) {
            is EntryCatalogueFeedsResult.Available -> result.feeds.firstOrNull { it.id == sourceFeedId }
                ?: throw SourceFeedWithdrawnException(sourceId, sourceFeedId)
            is EntryCatalogueFeedsResult.Unavailable -> throw EntryCatalogueUnavailableException(
                sourceId,
                result.reason,
            )
            is EntryCatalogueFeedsResult.Failed -> throw result.cause
        }
        return feed.filters
    }
}

/** The source [sourceId] no longer offers the feed [sourceFeedId]. */
class SourceFeedWithdrawnException(val sourceId: Long, val sourceFeedId: String) :
    Exception("Source $sourceId no longer offers the feed $sourceFeedId")
