package eu.kanade.tachiyomi.ui.browse.catalog

import eu.kanade.domain.source.model.FeedListingMode
import eu.kanade.domain.source.model.FilterStateNode
import eu.kanade.domain.source.model.SourceFeedPreset
import eu.kanade.domain.source.model.restoreSnapshot
import eu.kanade.domain.source.model.snapshot
import eu.kanade.tachiyomi.source.entry.EntryFilterList
import eu.kanade.tachiyomi.source.entry.filter.validationIssues
import eu.kanade.tachiyomi.source.filter.detachedCopy

/**
 * Takes in the source's filters once they load. A [genre] the catalogue opens for is picked in them, or searched for
 * as text where the source has no filter of that name; a query searched for meanwhile stands instead.
 */
internal fun CatalogViewModel.State.initializeForSource(
    sourceFilters: EntryFilterList,
    initialFilterSnapshot: List<FilterStateNode> = emptyList(),
    genre: String? = null,
): CatalogViewModel.State {
    val defaults = sourceFilters.detachedCopy()
    val filters = sourceFilters
    val restoration = filters.restoreSnapshot(initialFilterSnapshot)
    val query = (listing as? CatalogViewModel.Listing.Search)?.let { search ->
        search.query ?: genre?.takeUnless(filters::selectGenre)
    }
    val updatedListing = when (listing) {
        is CatalogViewModel.Listing.Search -> CatalogViewModel.Listing.Search(query, filters.detachedCopy())
        else -> listing
    }

    return withRepublishedDraftFilters(filters).copy(
        filterState = FilterUiState.Ready,
        filterResetPending = false,
        listing = updatedListing,
        defaultFilters = defaults,
        appliedFiltersReady = restoration.isCompatible && filters.validationIssues().isEmpty(),
        repairIssues = restoration.issues,
        repairNeedsSave = initialFilterSnapshot.isNotEmpty() &&
            (restoration.issues.isNotEmpty() || filters.validationIssues().isNotEmpty()),
        toolbarQuery = query,
    )
}

internal data class SavedPresetState(
    val listingMode: FeedListingMode,
    val query: String?,
    val filters: List<FilterStateNode>,
)

internal fun CatalogViewModel.State.toSavedPresetState(defaultFilters: EntryFilterList): SavedPresetState {
    val filterSnapshot = filters.snapshot()
    val hasEditedFilters = filterSnapshot != defaultFilters.snapshot()
    val listingMode = when {
        hasEditedFilters || draftMode == FeedListingMode.Search ||
            (draftMode == null && listing is CatalogViewModel.Listing.Search) -> FeedListingMode.Search
        draftMode == FeedListingMode.Popular ||
            (draftMode == null && listing == CatalogViewModel.Listing.Popular) -> FeedListingMode.Popular
        else -> FeedListingMode.Latest
    }
    val query = draftSearchQuery
        ?.trim()
        ?.takeIf { listingMode == FeedListingMode.Search && it.isNotEmpty() }

    return SavedPresetState(
        listingMode = listingMode,
        query = query,
        filters = filterSnapshot,
    )
}

/** Whether the draft no longer is what choosing [preset], which it came from, makes of the source's filters. */
internal fun CatalogViewModel.State.isDraftChangedFrom(preset: SourceFeedPreset): Boolean {
    val presetFilters = defaultFilters.detachedCopy()
    val _ = presetFilters.restoreSnapshot(preset.filters)
    val chosen = copy(filters = presetFilters, draftMode = preset.listingMode, draftQuery = preset.query)
    return toSavedPresetState(defaultFilters) != chosen.toSavedPresetState(defaultFilters)
}

/** The draft without [preset], which it came from, and the query that brought. One searched for since stays. */
internal fun CatalogViewModel.State.withoutPreset(preset: SourceFeedPreset): CatalogViewModel.State {
    val ownQuery = draftSearchQuery?.trim()?.takeIf { it.isNotEmpty() && it != preset.query }
    return copy(
        draftPresetId = null,
        draftMode = if (ownQuery == null) FeedListingMode.Popular else FeedListingMode.Search,
        draftQuery = ownQuery,
    )
}

/** The listing on screen, as a preset would save it. */
internal val CatalogViewModel.State.appliedPresetState: SavedPresetState
    get() = when (val current = listing) {
        CatalogViewModel.Listing.Popular -> SavedPresetState(
            FeedListingMode.Popular,
            null,
            defaultFilters.snapshot(),
        )
        CatalogViewModel.Listing.Latest -> SavedPresetState(
            FeedListingMode.Latest,
            null,
            defaultFilters.snapshot(),
        )
        is CatalogViewModel.Listing.Search -> SavedPresetState(
            FeedListingMode.Search,
            current.query?.trim()?.ifEmpty {
                null
            },
            current.filters.snapshot(),
        )
    }

internal val CatalogViewModel.State.hasUnappliedFilterChanges: Boolean
    get() = toSavedPresetState(defaultFilters) != appliedPresetState

/** A validated editor commit is the only filter-sheet action that replaces the result listing. */
internal fun CatalogViewModel.State.applyFilterDraft(): CatalogViewModel.State? {
    if (!canSaveFilterDraft || repairNeedsSave) return null
    val saved = toSavedPresetState(defaultFilters)
    val committed = copy(
        parkedSearch = null,
        toolbarQuery = saved.query,
        draftMode = null,
        draftQuery = null,
        appliedCustomPresetId = draftPresetId,
        appliedFiltersReady = true,
    )
    return when (saved.listingMode) {
        FeedListingMode.Popular -> committed.copy(listing = CatalogViewModel.Listing.Popular)
        FeedListingMode.Latest -> committed.copy(listing = CatalogViewModel.Listing.Latest)
        FeedListingMode.Search ->
            committed.withSearch(CatalogViewModel.Listing.Search(saved.query, filters.detachedCopy()))
    }
}

/** Draft loading and validation cannot suspend an already applied search. */
internal val CatalogViewModel.State.pageableListing: CatalogViewModel.Listing?
    get() = listing.takeUnless { it is CatalogViewModel.Listing.Search && !appliedFiltersReady }
