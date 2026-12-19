package app.katari.entry.interactions.catalogue.runtime

import androidx.paging.PagingSource
import app.katari.entry.interactions.catalogue.EntryCatalogueBrowseRequest
import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.entry.interactions.catalogue.EntryCatalogueFeedItem
import app.katari.entry.interactions.catalogue.EntryCatalogueFeedPage
import app.katari.entry.interactions.catalogue.EntryCatalogueFeedsResult
import app.katari.entry.interactions.catalogue.EntryCatalogueFilterNavigationResult
import app.katari.entry.interactions.catalogue.EntryCatalogueFilterSuggestionsResult
import app.katari.entry.interactions.catalogue.EntryCatalogueFiltersResult
import app.katari.entry.interactions.catalogue.EntryCatalogueListing
import app.katari.entry.interactions.catalogue.EntryCataloguePagedFilterRequest
import app.katari.entry.interactions.catalogue.EntryCatalogueSearchRequest
import app.katari.entry.interactions.catalogue.EntryCatalogueSearchResult
import app.katari.entry.interactions.catalogue.EntryCatalogueSourceInfo
import app.katari.entry.interactions.catalogue.EntryCatalogueSourceResolution
import app.katari.entry.interactions.catalogue.EntryCatalogueUnavailableReason
import app.katari.entry.interactions.catalogue.host.EntryCatalogueHostSource
import app.katari.entry.interactions.catalogue.host.EntryCatalogueHostSourceResolution
import app.katari.entry.interactions.catalogue.host.EntryCatalogueProviderHost
import app.katari.entry.interactions.catalogue.paging.EntryCatalogueFilterPagingSource
import app.katari.entry.interactions.catalogue.paging.EntryCataloguePagingSource
import app.katari.entry.interactions.source.EntrySourceRefreshFeature
import eu.kanade.tachiyomi.source.entry.EntryFilter
import eu.kanade.tachiyomi.source.entry.EntryFilterNavigationRequest
import eu.kanade.tachiyomi.source.entry.EntryFilterPageItem
import eu.kanade.tachiyomi.source.entry.EntryFilterTextInput
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedPageRequest
import kotlinx.coroutines.CancellationException
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.entry.adapter.toEntry
import tachiyomi.domain.entry.interactor.NetworkToLocalEntry
import tachiyomi.domain.entry.model.identity
import tachiyomi.domain.source.model.EntrySourceDescription

internal class DefaultEntryCatalogueFeature(
    private val host: EntryCatalogueProviderHost,
    private val networkToLocalEntry: NetworkToLocalEntry,
    private val sourceRefresh: EntrySourceRefreshFeature,
) : EntryCatalogueFeature {
    override val isInitialized = host.isInitialized

    override fun sources(): List<EntryCatalogueSourceInfo> {
        return host.sources().map { source -> source.toInfo() }
    }

    override fun source(sourceId: Long): EntryCatalogueSourceResolution {
        return when (val resolution = host.source(sourceId)) {
            is EntryCatalogueHostSourceResolution.Available -> {
                EntryCatalogueSourceResolution.Available(resolution.source.toInfo())
            }
            EntryCatalogueHostSourceResolution.Missing -> EntryCatalogueSourceResolution.Missing(sourceId)
            EntryCatalogueHostSourceResolution.Unsupported -> EntryCatalogueSourceResolution.Unsupported(sourceId)
        }
    }

    override fun description(sourceId: Long): EntrySourceDescription {
        return host.describe(sourceId)
    }

    override suspend fun filters(sourceId: Long): EntryCatalogueFiltersResult {
        val source = when (val resolution = source(sourceId)) {
            is EntryCatalogueSourceResolution.Available -> resolution.source
            is EntryCatalogueSourceResolution.Missing -> {
                return EntryCatalogueFiltersResult.Unavailable(EntryCatalogueUnavailableReason.SOURCE_MISSING)
            }
            is EntryCatalogueSourceResolution.Unsupported -> {
                return EntryCatalogueFiltersResult.Unavailable(EntryCatalogueUnavailableReason.CATALOGUE_UNSUPPORTED)
            }
        }
        return try {
            EntryCatalogueFiltersResult.Available(host.filters(source.id))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            EntryCatalogueFiltersResult.Failed(error)
        }
    }

    override suspend fun filterSuggestions(
        sourceId: Long,
        filter: EntryFilter.Autocomplete,
        input: EntryFilterTextInput,
    ): EntryCatalogueFilterSuggestionsResult {
        val source = when (val resolution = source(sourceId)) {
            is EntryCatalogueSourceResolution.Available -> resolution.source
            is EntryCatalogueSourceResolution.Missing -> {
                return EntryCatalogueFilterSuggestionsResult.Unavailable(
                    EntryCatalogueUnavailableReason.SOURCE_MISSING,
                )
            }
            is EntryCatalogueSourceResolution.Unsupported -> {
                return EntryCatalogueFilterSuggestionsResult.Unavailable(
                    EntryCatalogueUnavailableReason.CATALOGUE_UNSUPPORTED,
                )
            }
        }
        return try {
            val query = filter.getSuggestionQuery(input)
                ?.takeIf { it.length >= filter.options.minimumQueryLength }
                ?: return EntryCatalogueFilterSuggestionsResult.NotApplicable
            val suggestions = host.filterSuggestions(
                sourceId = source.id,
                filter = filter,
                input = input,
                query = query,
            )
                .distinctBy { it.id }
                .take(filter.options.maximumResults)
            EntryCatalogueFilterSuggestionsResult.Available(suggestions)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            EntryCatalogueFilterSuggestionsResult.Failed(error)
        }
    }

    override suspend fun filterNavigation(
        sourceId: Long,
        filter: EntryFilter.PagedGroup<*>,
        request: EntryFilterNavigationRequest,
    ): EntryCatalogueFilterNavigationResult {
        val source = when (val resolution = source(sourceId)) {
            is EntryCatalogueSourceResolution.Available -> resolution.source
            is EntryCatalogueSourceResolution.Missing -> {
                return EntryCatalogueFilterNavigationResult.Unavailable(
                    EntryCatalogueUnavailableReason.SOURCE_MISSING,
                )
            }
            is EntryCatalogueSourceResolution.Unsupported -> {
                return EntryCatalogueFilterNavigationResult.Unavailable(
                    EntryCatalogueUnavailableReason.CATALOGUE_UNSUPPORTED,
                )
            }
        }
        return try {
            EntryCatalogueFilterNavigationResult.Available(
                host.filterNavigation(source.id, filter, request),
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            EntryCatalogueFilterNavigationResult.Failed(error)
        }
    }

    override fun filterItems(
        request: EntryCataloguePagedFilterRequest,
    ): PagingSource<String, EntryFilterPageItem> {
        return EntryCatalogueFilterPagingSource(
            request = request,
            host = host,
            sourceResolution = source(request.sourceId),
        )
    }

    override fun paging(request: EntryCatalogueBrowseRequest) = EntryCataloguePagingSource(
        request = request,
        host = host,
        sourceResolution = source(request.sourceId),
        networkToLocalEntry = networkToLocalEntry,
    )

    override suspend fun search(request: EntryCatalogueSearchRequest): EntryCatalogueSearchResult {
        val source = when (val resolution = source(request.sourceId)) {
            is EntryCatalogueSourceResolution.Available -> resolution.source
            is EntryCatalogueSourceResolution.Missing -> {
                return EntryCatalogueSearchResult.Unavailable(EntryCatalogueUnavailableReason.SOURCE_MISSING)
            }
            is EntryCatalogueSourceResolution.Unsupported -> {
                return EntryCatalogueSearchResult.Unavailable(EntryCatalogueUnavailableReason.CATALOGUE_UNSUPPORTED)
            }
        }
        return try {
            val entries = host.page(
                sourceId = source.id,
                page = 1,
                listing = EntryCatalogueListing.Search(request.query, filters = host.backgroundFilters(source.id)),
            ).items
                .map { it.toEntry(source.id) }
                .filter { request.requiredType == null || it.type == request.requiredType }
                .distinctBy { it.identity() }
            EntryCatalogueSearchResult.Success(entries)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            EntryCatalogueSearchResult.Failed(error)
        }
    }

    override suspend fun feeds(sourceId: Long): EntryCatalogueFeedsResult {
        val source = when (val resolution = source(sourceId)) {
            is EntryCatalogueSourceResolution.Available -> resolution.source
            is EntryCatalogueSourceResolution.Missing -> {
                return EntryCatalogueFeedsResult.Unavailable(EntryCatalogueUnavailableReason.SOURCE_MISSING)
            }
            is EntryCatalogueSourceResolution.Unsupported -> {
                return EntryCatalogueFeedsResult.Unavailable(EntryCatalogueUnavailableReason.CATALOGUE_UNSUPPORTED)
            }
        }
        if (!source.offersFeeds) {
            return EntryCatalogueFeedsResult.Unavailable(EntryCatalogueUnavailableReason.FEEDS_UNSUPPORTED)
        }
        return try {
            EntryCatalogueFeedsResult.Available(withIOContext { host.feeds(source.id) })
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            EntryCatalogueFeedsResult.Failed(error)
        }
    }

    override suspend fun feedPage(sourceId: Long, request: EntryFeedPageRequest): EntryCatalogueFeedPage {
        val page = withIOContext { host.feedPage(sourceId, request) }
        val listed = page.items.map { it.entry.toEntry(sourceId) }.distinctBy { it.identity() }
        // Stored entries come back in the order they were given, under the active profile the listed ones don't name
        val stored = listed.map { it.identity() }.zip(networkToLocalEntry(listed)).toMap()
        val items = page.items.map { item ->
            val entry = stored.getValue(item.entry.toEntry(sourceId).identity())
            EntryCatalogueFeedItem(
                key = item.key,
                cursor = item.cursor,
                entry = entry,
                chapters = sourceRefresh.saveReleasedChildren(entry, item.chapters),
                publishedAt = item.publishedAt,
            )
        }
        return EntryCatalogueFeedPage(items, page.hasMore)
    }

    private fun EntryCatalogueHostSource.toInfo(): EntryCatalogueSourceInfo {
        val catalogue = checkNotNull(description.catalogue)
        return EntryCatalogueSourceInfo(
            id = id,
            name = name,
            language = description.language,
            supportedEntryTypes = description.supportedEntryTypes,
            itemOrientation = description.itemOrientation,
            supportsLatest = catalogue.supportsLatest,
            textSearchUsesFilters = catalogue.textSearchUsesFilters,
            offersFeeds = catalogue.offersFeeds,
        )
    }
}
