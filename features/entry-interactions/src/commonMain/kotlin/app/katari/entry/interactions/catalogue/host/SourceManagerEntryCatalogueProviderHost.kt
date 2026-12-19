package app.katari.entry.interactions.catalogue.host

import app.katari.entry.interactions.catalogue.EntryCatalogueListing
import app.katari.entry.interactions.catalogue.EntryCatalogueUnavailableException
import app.katari.entry.interactions.catalogue.EntryCatalogueUnavailableReason
import eu.kanade.tachiyomi.source.entry.EntryCatalogueSource
import eu.kanade.tachiyomi.source.entry.EntryFilter
import eu.kanade.tachiyomi.source.entry.EntryFilterList
import eu.kanade.tachiyomi.source.entry.EntryFilterNavigation
import eu.kanade.tachiyomi.source.entry.EntryFilterNavigationRequest
import eu.kanade.tachiyomi.source.entry.EntryFilterPage
import eu.kanade.tachiyomi.source.entry.EntryFilterPageRequest
import eu.kanade.tachiyomi.source.entry.EntryFilterSuggestion
import eu.kanade.tachiyomi.source.entry.EntryFilterTextInput
import eu.kanade.tachiyomi.source.entry.EntryPageResult
import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import eu.kanade.tachiyomi.source.entry.entryItemOrientation
import eu.kanade.tachiyomi.source.entry.feed.EntryFeed
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedPage
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedPageRequest
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedSource
import eu.kanade.tachiyomi.source.entry.filter.requireValidFilters
import eu.kanade.tachiyomi.source.entry.supportedEntryTypes
import eu.kanade.tachiyomi.source.filter.EntryFilterBinding
import eu.kanade.tachiyomi.source.filter.withSourceFilterValues
import tachiyomi.domain.source.model.EntryCatalogueDescription
import tachiyomi.domain.source.model.EntrySourceDescription
import tachiyomi.domain.source.model.UnifiedStubSource
import tachiyomi.domain.source.service.SourceManager
import java.util.concurrent.ConcurrentHashMap

internal class SourceManagerEntryCatalogueProviderHost(
    private val sourceManager: SourceManager,
) : EntryCatalogueProviderHost {
    private val filterBindings = ConcurrentHashMap<Long, EntryFilterBinding>()

    override val isInitialized = sourceManager.isInitialized

    override fun sources(): List<EntryCatalogueHostSource> {
        return sourceManager.getAll().mapNotNull(::catalogueSource)
    }

    override fun source(sourceId: Long): EntryCatalogueHostSourceResolution {
        val source = sourceManager.get(sourceId) ?: return EntryCatalogueHostSourceResolution.Missing
        return catalogueSource(source)
            ?.let(EntryCatalogueHostSourceResolution::Available)
            ?: EntryCatalogueHostSourceResolution.Unsupported
    }

    override fun describe(sourceId: Long): EntrySourceDescription {
        return describe(sourceManager.getOrStub(sourceId))
    }

    override fun describe(source: UnifiedSource): EntrySourceDescription {
        val catalogue = source as? EntryCatalogueSource
        return EntrySourceDescription(
            language = catalogue?.lang ?: (source as? UnifiedStubSource)?.lang.orEmpty(),
            supportedEntryTypes = source.supportedEntryTypes()?.toSet(),
            itemOrientation = source.entryItemOrientation(),
            catalogue = catalogue?.let {
                EntryCatalogueDescription(
                    supportsLatest = it.supportsLatest,
                    textSearchUsesFilters = it.textSearchUsesFilters,
                    offersFeeds = source is EntryFeedSource,
                )
            },
        )
    }

    override suspend fun filters(sourceId: Long): EntryFilterList {
        return filterBindings.getOrPut(sourceId) { EntryFilterBinding() }.captureFilters {
            catalogueProvider(sourceId).getFilterList()
        }
    }

    override suspend fun filterSuggestions(
        sourceId: Long,
        filter: EntryFilter.Autocomplete,
        input: EntryFilterTextInput,
        query: String,
    ): List<EntryFilterSuggestion> {
        catalogueProvider(sourceId)
        return filter.getSuggestions(input, query)
    }

    override suspend fun filterPage(
        sourceId: Long,
        filter: EntryFilter.PagedGroup<*>,
        request: EntryFilterPageRequest,
    ): EntryFilterPage {
        catalogueProvider(sourceId)
        return filter.getPage(request)
    }

    override suspend fun filterNavigation(
        sourceId: Long,
        filter: EntryFilter.PagedGroup<*>,
        request: EntryFilterNavigationRequest,
    ): EntryFilterNavigation {
        catalogueProvider(sourceId)
        return filter.getNavigation(request)
    }

    override suspend fun backgroundFilters(sourceId: Long): EntryFilterList {
        return filterBindings.getOrPut(sourceId) { EntryFilterBinding() }.captureFilters {
            catalogueProvider(sourceId).getFilterList()
        }
    }

    override suspend fun page(
        sourceId: Long,
        page: Int,
        listing: EntryCatalogueListing,
    ): EntryPageResult<SEntry> {
        val source = catalogueProvider(sourceId)
        return when (listing) {
            EntryCatalogueListing.Popular -> source.getPopularContent(page)
            EntryCatalogueListing.Latest -> source.getLatestUpdates(page)
            is EntryCatalogueListing.Search -> {
                listing.filters.requireValidFilters()
                listing.filters.withSourceFilterValues { source.getSearchContent(page, listing.query, it) }
            }
        }
    }

    override suspend fun feeds(sourceId: Long): List<EntryFeed> {
        val binding = filterBindings.getOrPut(sourceId) { EntryFilterBinding() }
        return feedProvider(sourceId).getFeeds().map { feed ->
            EntryFeed(feed.id, feed.name, binding.captureFilters { feed.filters })
        }
    }

    override suspend fun feedPage(sourceId: Long, request: EntryFeedPageRequest): EntryFeedPage {
        val source = feedProvider(sourceId)
        request.filters.requireValidFilters()
        return request.filters.withSourceFilterValues { filters ->
            source.getFeedPage(EntryFeedPageRequest(request.feedId, filters, request.direction, request.anchor))
        }
    }

    private fun catalogueSource(source: UnifiedSource): EntryCatalogueHostSource? {
        if (source !is EntryCatalogueSource) return null
        return EntryCatalogueHostSource(
            id = source.id,
            name = source.name,
            description = describe(source),
        )
    }

    @IgnorableReturnValue
    private fun catalogueProvider(sourceId: Long): UnifiedSource {
        val source = sourceManager.get(sourceId)
            ?: throw EntryCatalogueUnavailableException(sourceId, EntryCatalogueUnavailableReason.SOURCE_MISSING)
        if (source !is EntryCatalogueSource) {
            throw EntryCatalogueUnavailableException(sourceId, EntryCatalogueUnavailableReason.CATALOGUE_UNSUPPORTED)
        }
        return source
    }

    private fun feedProvider(sourceId: Long): EntryFeedSource {
        return catalogueProvider(sourceId) as? EntryFeedSource
            ?: throw EntryCatalogueUnavailableException(sourceId, EntryCatalogueUnavailableReason.FEEDS_UNSUPPORTED)
    }
}
