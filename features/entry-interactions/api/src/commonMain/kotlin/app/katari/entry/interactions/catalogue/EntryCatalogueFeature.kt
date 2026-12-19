package app.katari.entry.interactions.catalogue

import androidx.paging.PagingSource
import eu.kanade.tachiyomi.source.entry.EntryFilter
import eu.kanade.tachiyomi.source.entry.EntryFilterNavigationRequest
import eu.kanade.tachiyomi.source.entry.EntryFilterPageItem
import eu.kanade.tachiyomi.source.entry.EntryFilterTextInput
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedPageRequest
import kotlinx.coroutines.flow.StateFlow
import tachiyomi.domain.source.model.CatalogListItem
import tachiyomi.domain.source.model.EntrySourceDescription

/** Feature-owned application boundary for Catalogue availability and execution. */
interface EntryCatalogueFeature {
    val isInitialized: StateFlow<Boolean>

    fun sources(): List<EntryCatalogueSourceInfo>

    fun source(sourceId: Long): EntryCatalogueSourceResolution

    fun description(sourceId: Long): EntrySourceDescription

    suspend fun filters(sourceId: Long): EntryCatalogueFiltersResult

    suspend fun filterSuggestions(
        sourceId: Long,
        filter: EntryFilter.Autocomplete,
        input: EntryFilterTextInput,
    ): EntryCatalogueFilterSuggestionsResult

    suspend fun filterNavigation(
        sourceId: Long,
        filter: EntryFilter.PagedGroup<*>,
        request: EntryFilterNavigationRequest,
    ): EntryCatalogueFilterNavigationResult

    fun filterItems(request: EntryCataloguePagedFilterRequest): PagingSource<String, EntryFilterPageItem>

    fun paging(request: EntryCatalogueBrowseRequest): PagingSource<Long, CatalogListItem>

    suspend fun search(request: EntryCatalogueSearchRequest): EntryCatalogueSearchResult

    suspend fun feeds(sourceId: Long): EntryCatalogueFeedsResult

    /**
     * Loads a page of one of the source's feeds and saves its entries and release chapters here. Throws what the
     * source threw, and [EntryCatalogueUnavailableException] when the source is gone or offers no feeds.
     */
    suspend fun feedPage(sourceId: Long, request: EntryFeedPageRequest): EntryCatalogueFeedPage
}
