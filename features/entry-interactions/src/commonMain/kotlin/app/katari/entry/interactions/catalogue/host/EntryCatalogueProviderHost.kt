package app.katari.entry.interactions.catalogue.host

import app.katari.entry.interactions.catalogue.EntryCatalogueListing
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
import eu.kanade.tachiyomi.source.entry.feed.EntryFeed
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedPage
import eu.kanade.tachiyomi.source.entry.feed.EntryFeedPageRequest
import kotlinx.coroutines.flow.StateFlow
import tachiyomi.domain.source.model.EntrySourceDescription

internal interface EntryCatalogueProviderHost {
    val isInitialized: StateFlow<Boolean>

    fun sources(): List<EntryCatalogueHostSource>

    fun source(sourceId: Long): EntryCatalogueHostSourceResolution

    fun describe(sourceId: Long): EntrySourceDescription

    fun describe(source: UnifiedSource): EntrySourceDescription

    suspend fun filters(sourceId: Long): EntryFilterList

    suspend fun filterSuggestions(
        sourceId: Long,
        filter: EntryFilter.Autocomplete,
        input: EntryFilterTextInput,
        query: String,
    ): List<EntryFilterSuggestion>

    suspend fun filterPage(
        sourceId: Long,
        filter: EntryFilter.PagedGroup<*>,
        request: EntryFilterPageRequest,
    ): EntryFilterPage

    suspend fun filterNavigation(
        sourceId: Long,
        filter: EntryFilter.PagedGroup<*>,
        request: EntryFilterNavigationRequest,
    ): EntryFilterNavigation {
        return filter.getNavigation(request)
    }

    suspend fun backgroundFilters(sourceId: Long): EntryFilterList

    suspend fun page(
        sourceId: Long,
        page: Int,
        listing: EntryCatalogueListing,
    ): EntryPageResult<SEntry>

    suspend fun feeds(sourceId: Long): List<EntryFeed>

    suspend fun feedPage(sourceId: Long, request: EntryFeedPageRequest): EntryFeedPage
}

internal data class EntryCatalogueHostSource(
    val id: Long,
    val name: String,
    val description: EntrySourceDescription,
)

internal sealed interface EntryCatalogueHostSourceResolution {
    data class Available(val source: EntryCatalogueHostSource) : EntryCatalogueHostSourceResolution

    data object Missing : EntryCatalogueHostSourceResolution

    data object Unsupported : EntryCatalogueHostSourceResolution
}
