package eu.kanade.tachiyomi.ui.browse.catalog

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.cachedIn
import androidx.paging.filter
import androidx.paging.map
import app.katari.core.common.CustomPreferences
import app.katari.core.common.HomeScreenTabs
import app.katari.core.common.browseLongPressActionPriorityForSource
import app.katari.core.common.sanitizeBrowseLongPressActionPriority
import app.katari.entry.interactions.catalogue.EntryCatalogueBrowseRequest
import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.entry.interactions.catalogue.EntryCatalogueFilterNavigationResult
import app.katari.entry.interactions.catalogue.EntryCatalogueFilterSuggestionsResult
import app.katari.entry.interactions.catalogue.EntryCatalogueListing
import app.katari.entry.interactions.catalogue.EntryCataloguePagedFilterRequest
import app.katari.entry.interactions.catalogue.EntryCatalogueSourceResolution
import app.katari.entry.interactions.library.membership.EntryLibraryAddRequest
import app.katari.entry.interactions.library.membership.EntryLibraryAddResult
import app.katari.entry.interactions.library.membership.EntryLibraryCategorySelection
import app.katari.entry.interactions.library.membership.EntryLibraryDuplicatePolicy
import app.katari.entry.interactions.library.membership.EntryLibraryMembershipFeature
import app.katari.entry.interactions.library.membership.EntryLibraryRemovalResult
import app.katari.entry.interactions.media.EntryImmersiveAvailability
import app.katari.entry.interactions.media.EntryImmersiveContext
import app.katari.entry.interactions.media.EntryImmersiveFeature
import app.katari.entry.interactions.media.EntryImmersiveSourceAvailability
import app.katari.entry.interactions.media.EntryPreviewAvailability
import app.katari.entry.interactions.media.EntryPreviewContext
import app.katari.entry.interactions.media.EntryPreviewFeature
import app.katari.entry.interactions.source.EntrySourceHomeFeature
import app.katari.entry.interactions.source.EntrySourceHomeResolution
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.core.preference.asState
import eu.kanade.domain.source.interactor.GetIncognitoState
import eu.kanade.domain.source.model.CATALOGUE_LATEST_QUERY
import eu.kanade.domain.source.model.CATALOGUE_POPULAR_QUERY
import eu.kanade.domain.source.model.FeedListingMode
import eu.kanade.domain.source.model.FilterRestoreIssue
import eu.kanade.domain.source.model.FilterStateNode
import eu.kanade.domain.source.model.SourceFeedPreset
import eu.kanade.domain.source.model.applySnapshot
import eu.kanade.domain.source.model.restoreSnapshot
import eu.kanade.domain.source.model.snapshot
import eu.kanade.domain.source.service.BrowseFeedService
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.browse.components.catalogShowsTypeBadge
import eu.kanade.presentation.library.LibraryRemoval
import eu.kanade.tachiyomi.source.entry.EntryFilterList
import eu.kanade.tachiyomi.source.entry.EntryFilterNavigationRequest
import eu.kanade.tachiyomi.source.entry.EntryFilterPageItem
import eu.kanade.tachiyomi.source.entry.EntryFilterPageLoadReason
import eu.kanade.tachiyomi.source.entry.EntryFilterPageScope
import eu.kanade.tachiyomi.source.entry.EntryFilterTextInput
import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.filter.validationIssues
import eu.kanade.tachiyomi.source.entry.supportedEntryTypes
import eu.kanade.tachiyomi.source.filter.detachedCopy
import eu.kanade.tachiyomi.ui.base.observation.ObservedItemStore
import eu.kanade.tachiyomi.ui.browse.catalog.local.LocalCatalogTitles
import eu.kanade.tachiyomi.ui.browse.catalog.local.LocalTitlesShown
import eu.kanade.tachiyomi.ui.browse.source.browse.filter.paged.PagedFilterBrowseSession
import eu.kanade.tachiyomi.ui.browse.source.browse.filter.paged.PagedFilterBrowseSessionStore
import eu.kanade.tachiyomi.ui.category.CategoryEditReturn
import eu.kanade.tachiyomi.ui.entry.merge.MergeWithFlow
import eu.kanade.tachiyomi.ui.entry.open.EntryTapTarget
import eu.kanade.tachiyomi.ui.entry.open.GetEntryTapTarget
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.plus
import logcat.LogPriority
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.mapAsCheckboxState
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.interactor.GetLibraryEntries
import tachiyomi.domain.entry.model.DuplicateEntryCandidate
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.domain.source.model.CatalogListItem
import tachiyomi.domain.source.model.SourceDisplayInfo
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.*
import java.util.UUID
import eu.kanade.tachiyomi.source.entry.EntryFilter as SourceModelFilter

internal val CatalogListItem.entry: Entry
    get() = (this as CatalogListItem.EntryItem).entry

@AssistedInject
class CatalogViewModel(
    @Assisted private val sourceId: Long,
    @Assisted listingQuery: String?,
    @Assisted private val initialGenre: String?,
    @Assisted private val migrationEntryType: EntryType?,
    @Assisted private val initialFilterSnapshot: List<FilterStateNode>,
    @Assisted private val initialPresetId: String?,
    @Assisted openFilterSheetOnStart: Boolean,
    @Assisted feedProfileId: Long?,
    private val sourceManager: SourceManager,
    val sourcePreferences: SourcePreferences,
    customPreferences: CustomPreferences,
    activeBrowseFeedService: BrowseFeedService,
    libraryPreferences: LibraryPreferences,
    private val getEntry: GetEntry,
    private val getEntryTapTarget: GetEntryTapTarget,
    private val entryLibraryMembershipFeature: EntryLibraryMembershipFeature,
    mergeWithFactory: MergeWithFlow.Factory,
    private val getLibraryEntries: GetLibraryEntries,
    private val entryPreviewFeature: EntryPreviewFeature,
    private val entryImmersiveFeature: EntryImmersiveFeature,
    private val entryCatalogueFeature: EntryCatalogueFeature,
    private val entrySourceHomeFeature: EntrySourceHomeFeature,
    private val getIncognitoState: GetIncognitoState,
    getCategories: GetCategories,
    localCatalogTitles: LocalCatalogTitles,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(
            sourceId: Long,
            listingQuery: String?,
            initialGenre: String?,
            migrationEntryType: EntryType?,
            initialFilterSnapshot: List<FilterStateNode>,
            initialPresetId: String?,
            openFilterSheetOnStart: Boolean,
            feedProfileId: Long?,
        ): CatalogViewModel
    }

    private val browseFeedService =
        feedProfileId?.let(activeBrowseFeedService::forProfile) ?: activeBrowseFeedService

    val state: StateFlow<CatalogViewModel.State>
        field = MutableStateFlow<CatalogViewModel.State>(initialCatalogState(listingQuery))

    val categoryEditReturn = CategoryEditReturn(viewModelScope, getCategories)

    private val typeBadges by libraryPreferences.entryTypeBadge.asState(viewModelScope)
    val showsTypeBadge: Boolean
        get() = catalogShowsTypeBadge(sourceManager.get(sourceId)?.supportedEntryTypes(), typeBadges)
    private val homeScreenTabs by customPreferences.homeScreenTabs.asState(viewModelScope)

    /** Whether Feeds is in the navigation; a search or preset can be added as a feed only then. */
    val feedsEnabled: Boolean
        get() = HomeScreenTabs.Feeds.name in homeScreenTabs
    private val defaultBrowseLongPressActionPriority by
        customPreferences.browseLongPressActionPriority.asState(viewModelScope)
    private val browseLongPressActionOverrides by
        customPreferences.browseLongPressActionOverrides.asState(viewModelScope)
    val browseLongPressActionPriority: List<CustomPreferences.BrowseLongPressAction>
        get() = browseLongPressActionPriorityForSource(
            sourceId = sourceId,
            defaultPriority = defaultBrowseLongPressActionPriority,
            overrides = browseLongPressActionOverrides,
        )

    private val filterLoader = CatalogFilterLoader(entryCatalogueFeature)
    private val presetHelper = CatalogPresetHelper(sourceId, browseFeedService, entryCatalogueFeature)

    // A feed the source offers edits that feed's filters rather than its catalogue's
    private val sourceFeedId: String? by lazy { presetHelper.customPreset(initialPresetId)?.sourceFeedId }
    private val pagedFilterBrowseSessions = PagedFilterBrowseSessionStore(viewModelScope)
    private val pagedFilterEdits = CatalogPagedFilterEdits(viewModelScope) { pending ->
        state.update { it.copy(pendingFilterEdits = pending) }
    }
    private val filterReset = CatalogFilterReset(
        state = state,
        loadFilters = { filterLoader.load(sourceId, sourceFeedId) },
        discardEdits = { pagedFilterEdits.discard() },
        retainSessions = pagedFilterBrowseSessions::retain,
    )
    val mergeWith: MergeWithFlow = mergeWithFactory.create(viewModelScope, onMerged = {})

    /** Null for every other source. */
    val localTitles: LocalCatalogTitles? = localCatalogTitles.takeIf { sourceId == LOCAL_SOURCE_ID }

    /** Null where titles join the library one by one. A sync server can hold more of them than anyone adds so. */
    val selection: CatalogSelection? = if (localTitles != null) CatalogSelection() else null

    /** Where the pages of the listing shown now come from, to have them read again. */
    @Volatile
    private var listedPages: InvalidatingPagingSourceFactory<Long, CatalogListItem>? = null

    private val _events = Channel<Event>(Channel.UNLIMITED)
    val events: Flow<Event> = _events.receiveAsFlow()

    val catalogSource =
        (entryCatalogueFeature.source(sourceId) as? EntryCatalogueSourceResolution.Available)?.source
    val isImmersiveSourceAvailable: Boolean
        get() = entryImmersiveFeature.sourceAvailability(sourceManager.get(sourceId)) is
            EntryImmersiveSourceAvailability.Available

    init {
        if (localTitles != null) {
            viewModelScope.launchIO { localTitles.gone.collect { listedPages?.invalidate() } }
        }
        if (catalogSource == null) {
            state.update { it.copy(filterState = FilterUiState.Unavailable) }
        } else {
            viewModelScope.launchIO {
                loadFilters(initialFilterSnapshot = initialFilterSnapshot)
            }
            if (openFilterSheetOnStart) {
                state.update { it.copy(dialog = Dialog.Filter) }
            }

            if (!getIncognitoState.await(sourceId)) {
                sourcePreferences.lastUsedSource.set(sourceId)
            }
        }
    }

    private val hideInLibraryItems = sourcePreferences.hideInLibraryItems.get()
    private val highestContentRating = sourcePreferences.highestContentRating.get()
    private val catalogItemStore = ObservedItemStore<Long, CatalogListItem.EntryItem>(
        scope = viewModelScope + Dispatchers.IO,
        keyOf = { it.entry.id },
    ) { entryIds ->
        getEntry.subscribe(entryIds).map { entries ->
            entries.map { CatalogListItem.EntryItem(it, sourceItemOrientation) }
        }
    }

    val catalogPagerFlowFlow = state.map { it.pageableListing }
        .distinctUntilChanged()
        .map { listing ->
            if (catalogSource == null || listing == null) {
                emptyFlow()
            } else {
                val request = EntryCatalogueBrowseRequest(sourceId, listing.toFeatureListing())
                val pages = InvalidatingPagingSourceFactory { entryCatalogueFeature.paging(request) }
                listedPages = pages
                Pager(PagingConfig(pageSize = 25), pagingSourceFactory = pages).flow.map { pagingData ->
                    pagingData.map<CatalogListItem, StateFlow<CatalogListItem?>> { item ->
                        val entryItem = item as CatalogListItem.EntryItem
                        catalogItemStore.seed(entryItem)
                    }
                        .filter { migrationEntryType == null || it.value?.entryType == migrationEntryType }
                        .filter { !hideInLibraryItems || it.value?.favorite != true }
                        .filter { it.value?.isRatedWithin(highestContentRating) != false }
                }
                    .cachedIn(viewModelScope + Dispatchers.IO)
                    .placedAsChosen()
            }
        }
        .stateIn(viewModelScope + Dispatchers.IO, SharingStarted.Lazily, emptyFlow())

    /** Local source lists all its titles at once, so choosing between them asks it for nothing. */
    private fun Flow<PagingData<StateFlow<CatalogListItem?>>>.placedAsChosen() = localTitles?.let { titles ->
        combine(titles.shown) { pagingData, shown ->
            if (shown == null || shown == LocalTitlesShown.ALL) {
                pagingData
            } else {
                pagingData.filter { item -> item.value?.let { titles.shows(it.entry, shown) } != false }
            }
        }
    } ?: this

    val sourceName: String
        get() = catalogSource?.let { sourceDisplayInfo.name } ?: ""

    val sourceDisplayInfo: SourceDisplayInfo
        get() = sourceManager.getDisplayInfo(sourceId)

    val supportsLatest: Boolean
        get() = presetHelper.supportsLatest

    /** False when a typed query makes the source ignore the filters. */
    val textSearchUsesFilters: Boolean
        get() = (entryCatalogueFeature.source(sourceId) as? EntryCatalogueSourceResolution.Available)
            ?.source
            ?.textSearchUsesFilters != false

    val sourceItemOrientation: EntryItemOrientation
        get() = catalogSource?.itemOrientation ?: EntryItemOrientation.VERTICAL

    val homeUrl: String?
        get() = (entrySourceHomeFeature.resolve(sourceId) as? EntrySourceHomeResolution.Available)?.url

    /** With [leavesPreset] the draft also lets go of the preset it came from. A feed can't, as its filters are one. */
    fun resetFilters(leavesPreset: Boolean = false) {
        if (catalogSource == null) return
        draftCustomPreset()?.takeIf { leavesPreset }?.let { preset -> state.update { it.withoutPreset(preset) } }
        viewModelScope.launchIO {
            filterReset.reset()
        }
    }

    fun resetFilterGroup(filter: SourceModelFilter<*>) {
        pagedFilterEdits.discard(filter)
        eu.kanade.tachiyomi.ui.browse.source.browse.filter.resetFilterToDefault(
            filter,
            state.value.filters,
            state.value.defaultFilters,
        )
        setFilters(state.value.filters)
    }

    fun editPagedFilterItem(
        group: SourceModelFilter.PagedGroup<*>,
        item: EntryFilterPageItem,
        updated: SourceModelFilter<*>,
        onComplete: (Boolean) -> Unit,
    ) {
        pagedFilterEdits.submit(group, item, updated) { success ->
            setFilters(state.value.filters)
            onComplete(success)
        }
    }

    fun applyDraftFilters(): Boolean {
        val applied = state.value.applyFilterDraft() ?: return false
        state.value = applied
        return true
    }

    fun resolvePresetIssue(issue: FilterRestoreIssue, remove: Boolean) {
        val target = issue.target
        if (remove && target != null) {
            eu.kanade.tachiyomi.ui.browse.source.browse.filter.resetFilterToDefault(
                target,
                state.value.filters,
                state.value.defaultFilters,
            )
        }
        state.update {
            val withDraft = if (remove && target != null) {
                it.withRepublishedDraftFilters(it.filters)
            } else {
                it
            }
            withDraft.copy(
                repairIssues = withDraft.repairIssues.filterNot { candidate -> candidate === issue },
            )
        }
    }

    fun saveDraftToPreset() {
        val current = state.value
        if (!current.canSaveFilterDraft) return
        val preset = presetHelper.customPreset(current.draftPresetId) ?: return
        val saved = current.toSavedPresetState(current.defaultFilters)
        viewModelScope.launchIO {
            presetHelper.savePreset(
                preset.copy(filters = saved.filters, listingMode = saved.listingMode, query = saved.query),
            )
        }
        state.update { it.copy(repairNeedsSave = false) }
    }

    fun setListing(listing: Listing) {
        state.update { it.switchListing(listing) }
    }

    /** Resets one applied filter value to its default and re-runs the search. */
    fun removeAppliedFilter(path: List<Int>) {
        state.update { it.withoutAppliedFilter(path) }
    }

    /** Returns to the parked search when another listing is shown, otherwise edits the filters if the source has any. */
    fun onSearchButtonClick() {
        val current = state.value
        val parked = current.restorableSearch
        when {
            parked != null -> setListing(parked)
            current.filtersOffered == true -> openFilterSheet()
        }
    }

    fun setFilters(filters: EntryFilterList) {
        pagedFilterBrowseSessions.retain(filters)
        state.update { it.withRepublishedDraftFilters(filters) }
    }

    suspend fun filterSuggestions(
        filter: SourceModelFilter.Autocomplete,
        input: EntryFilterTextInput,
    ): EntryCatalogueFilterSuggestionsResult {
        return withIOContext {
            entryCatalogueFeature.filterSuggestions(
                sourceId = sourceId,
                filter = filter,
                input = input,
            )
        }
    }

    fun pagedFilterItems(
        filter: SourceModelFilter.PagedGroup<*>,
        scope: EntryFilterPageScope,
        query: String?,
        initialLoadReason: EntryFilterPageLoadReason,
        initialAnchor: String?,
    ): PagingSource<String, EntryFilterPageItem> {
        return entryCatalogueFeature.filterItems(
            EntryCataloguePagedFilterRequest(
                sourceId = sourceId,
                filter = filter,
                scope = scope,
                query = query,
                initialLoadReason = initialLoadReason,
                initialAnchor = initialAnchor,
            ),
        )
    }

    suspend fun pagedFilterNavigation(
        filter: SourceModelFilter.PagedGroup<*>,
        scope: EntryFilterPageScope,
        query: String?,
    ): EntryCatalogueFilterNavigationResult {
        return withIOContext {
            entryCatalogueFeature.filterNavigation(
                sourceId = sourceId,
                filter = filter,
                request = EntryFilterNavigationRequest(scope, query),
            )
        }
    }

    fun pagedFilterBrowseSession(filter: SourceModelFilter.PagedGroup<*>): PagedFilterBrowseSession {
        return pagedFilterBrowseSessions.session(filter)
    }

    fun search(query: String) {
        val searched = state.updateAndGet { it.searchWithAppliedFilters(query) }
        if (searched.hasUnappliedFilterChanges && (textSearchUsesFilters || query.isBlank())) {
            _events.trySend(Event.SearchKeptUnappliedFilters)
        }
    }

    fun openFilterSheet() {
        if (catalogSource == null) return
        state.update { it.copy(dialog = Dialog.Filter) }
        if (state.value.filterState is FilterUiState.Uninitialized) {
            viewModelScope.launchIO {
                loadFilters()
            }
        }
    }

    fun retryFilterLoad() {
        if (catalogSource == null) return
        viewModelScope.launchIO {
            if (state.value.filterResetPending) {
                filterReset.reset()
            } else {
                loadFilters(initialFilterSnapshot)
            }
        }
    }

    private suspend fun loadFilters(initialFilterSnapshot: List<FilterStateNode> = emptyList()) {
        pagedFilterEdits.discard()
        state.update { it.copy(filterState = FilterUiState.Loading(it.filtersOffered)) }

        runCatching {
            filterLoader.load(sourceId, sourceFeedId)
        }.onSuccess { sourceFilters ->
            pagedFilterBrowseSessions.retain(sourceFilters)
            state.update {
                it.initializeForSource(
                    sourceFilters = sourceFilters,
                    initialFilterSnapshot = initialFilterSnapshot,
                    genre = initialGenre,
                ).copy(
                    filterState = FilterUiState.Ready,
                    draftPresetId = initialPresetId,
                    appliedCustomPresetId = initialPresetId,
                )
            }
            val original = presetHelper.customPreset(initialPresetId)
            if (original != null && original.filters == initialFilterSnapshot && state.value.canSaveFilterDraft) {
                browseFeedService.migratePresetFilters(original, state.value.filters.snapshot())
            }
        }.onFailure { throwable ->
            state.update {
                it.copy(
                    filterState = FilterUiState.Error(throwable),
                )
            }
        }
    }

    private suspend fun freshResolvedFilters(): EntryFilterList? {
        return runCatching {
            filterLoader.load(sourceId, sourceFeedId)
        }.onFailure { throwable ->
            state.update {
                it.copy(
                    filterState = FilterUiState.Error(throwable),
                )
            }
        }.getOrNull()
    }

    // region Library actions

    fun addFavorite(item: CatalogListItem) {
        addFavorite(item.entry)
    }

    fun addFavorite(entry: Entry) {
        viewModelScope.launchIO {
            applyLibraryAdd(
                EntryLibraryAddRequest(entry, duplicatePolicy = EntryLibraryDuplicatePolicy.ALLOW),
            )
        }
    }

    fun addFavorites(entries: List<Entry>, categoryIds: List<Long>) {
        viewModelScope.launchIO { addAll(entries, EntryLibraryCategorySelection.Selected(categoryIds)) }
    }

    fun addSelectionToLibrary() {
        val ids = selection?.ids?.value.orEmpty()
        viewModelScope.launchIO {
            addAll(ids.mapNotNull { getEntry.await(it) }, EntryLibraryCategorySelection.ResolveDefault)
        }
    }

    private suspend fun addAll(entries: List<Entry>, categories: EntryLibraryCategorySelection) {
        entries.forEachIndexed { index, entry ->
            val request = EntryLibraryAddRequest(entry, EntryLibraryDuplicatePolicy.ALLOW, categories)
            when (val result = entryLibraryMembershipFeature.add(request)) {
                is EntryLibraryAddResult.CategorySelectionRequired -> {
                    askForCategories(entries.drop(index), result)
                    return
                }
                is EntryLibraryAddResult.Failed -> logcat(LogPriority.ERROR, result.cause)
                is EntryLibraryAddResult.Added,
                is EntryLibraryAddResult.AlreadyInLibrary,
                is EntryLibraryAddResult.DuplicateCandidates,
                -> Unit
            }
        }
        selection?.clear()
        setDialog(null)
    }

    private fun askForCategories(entries: List<Entry>, required: EntryLibraryAddResult.CategorySelectionRequired) =
        setDialog(
            Dialog.ChangeEntryCategory(
                entries,
                required.categories.mapAsCheckboxState { it.id in required.selectedCategoryIds },
            ),
        )

    fun confirmBrowseLibraryAction(item: CatalogListItem) {
        confirmBrowseLibraryAction(item.entry)
    }

    fun confirmBrowseLibraryAction(entry: Entry) {
        viewModelScope.launchIO {
            handleLibraryAction(entry)
        }
    }

    /**
     * The library button of a title shown on its own, such as the immersive view's: the library action at once, or, where
     * the library holds entries to merge it with, a choice of it and Merge with.
     */
    fun chooseLibraryAction(entry: Entry) {
        viewModelScope.launchIO {
            if (getLibraryEntries.await().isNotEmpty() && mergeWith.offers(entry)) {
                setDialog(Dialog.LibraryActionChooser(entry, offersMergeWith = true))
            } else {
                handleLibraryAction(entry)
            }
        }
    }

    /** Runs the long-press action for [item]; [isRelease] when it stands for a release of its entry in a feed. */
    internal suspend fun onItemLongClick(
        item: CatalogListItem,
        isRelease: Boolean = false,
    ): BrowseLongPressOutcome {
        val immersiveAvailable = entryImmersiveFeature.availability(
            EntryImmersiveContext(
                entry = item.entry,
                source = sourceManager.get(item.entry.source),
            ),
        ) is EntryImmersiveAvailability.Available
        return when (
            resolveBrowseLongPressAction(
                priority = browseLongPressActionPriority,
                immersiveAvailable = immersiveAvailable,
                previewEnabled = entryPreviewFeature.availability(
                    EntryPreviewContext(
                        entry = item.entry,
                        source = sourceManager.getOrStub(item.entry.source),
                    ),
                ) is EntryPreviewAvailability.Available,
                tapOpensContent = isRelease || getEntryTapTarget.await(item.entry.id) != EntryTapTarget.Details,
            )
        ) {
            CustomPreferences.BrowseLongPressAction.LIBRARY_ACTION -> {
                showLibraryActionChooserOrHandle(item.entry)
                BrowseLongPressOutcome.Handled
            }
            CustomPreferences.BrowseLongPressAction.PREVIEW -> {
                setDialog(Dialog.EntryPreview(item.entry.id))
                BrowseLongPressOutcome.Handled
            }
            CustomPreferences.BrowseLongPressAction.IMMERSIVE -> BrowseLongPressOutcome.StartImmersive
            CustomPreferences.BrowseLongPressAction.OPEN_SERIES -> BrowseLongPressOutcome.OpenDetails
        }
    }

    private suspend fun handleLibraryAction(entry: Entry) {
        if (entry.favorite) {
            setDialog(
                Dialog.RemoveEntry(
                    LibraryRemoval(
                        question = entryLibraryMembershipFeature.askRemoval(listOf(entry)),
                        names = listOf(entry.displayTitle),
                    ),
                ),
            )
            return
        }

        setDialog(Dialog.CheckingDuplicates)
        applyLibraryAdd(EntryLibraryAddRequest(entry))
    }

    fun removeFromLibrary(removal: LibraryRemoval, removeDownloads: Boolean) {
        viewModelScope.launchNonCancellable {
            when (val result = entryLibraryMembershipFeature.remove(removal.question, removeDownloads)) {
                is EntryLibraryRemovalResult.Failed -> logcat(LogPriority.ERROR, result.cause)
                is EntryLibraryRemovalResult.LockedInMerge -> {
                    val locked = result.members.first()
                    _events.trySend(
                        Event.LockedInMerge(locked.member.displayTitle, locked.mergedEntry.displayTitle),
                    )
                }
                is EntryLibraryRemovalResult.Removed,
                EntryLibraryRemovalResult.NoChange,
                -> Unit
            }
        }
    }

    private suspend fun applyLibraryAdd(request: EntryLibraryAddRequest) {
        when (val result = entryLibraryMembershipFeature.add(request)) {
            is EntryLibraryAddResult.DuplicateCandidates -> setDialog(
                Dialog.DuplicateEntry(result.entry, result.candidates),
            )
            is EntryLibraryAddResult.CategorySelectionRequired -> askForCategories(listOf(result.entry), result)
            is EntryLibraryAddResult.Failed -> {
                setDialog(null)
                logcat(LogPriority.ERROR, result.cause)
            }
            is EntryLibraryAddResult.Added,
            is EntryLibraryAddResult.AlreadyInLibrary,
            -> setDialog(null)
        }
    }

    fun leaveToEditCategories(entries: List<Entry>, picked: List<CheckboxState<Category>>) {
        categoryEditReturn.leave(picked) { selection, added ->
            setDialog(Dialog.ChangeEntryCategory(entries, selection, added))
        }
    }

    fun showMigrateEntryDialog(current: Entry, target: Entry) {
        setDialog(Dialog.MigrateEntry(current = current, target = target))
    }

    // endregion

    // region Merge

    fun showMergeTargetPicker(item: CatalogListItem) {
        showMergeTargetPicker(item.entry)
    }

    fun showMergeTargetPicker(entry: Entry) {
        // The picker replaces the menu or preview it was opened from
        setDialog(null)
        mergeWith.start(entry)
    }

    // endregion

    // region Presets

    /** Asks for a name to save the filter sheet's draft under, as a preset or, with [addsFeed], a feed of it. */
    fun showSavePresetDialog(addsFeed: Boolean = false) {
        val current = state.value
        if ((addsFeed && !feedsEnabled) || !current.canSaveFilterDraft) return
        setDialog(
            Dialog.SavePreset(
                mode = Dialog.SavePreset.Mode.Create,
                name = "",
                chronological =
                current.toSavedPresetState(current.defaultFilters).listingMode != FeedListingMode.Popular,
                addsFeed = addsFeed,
            ),
        )
    }

    /**
     * Asks for a name to save the search on screen under, whatever the filter sheet's draft holds, as a preset or,
     * with [addsFeed], a feed of it.
     */
    fun showSaveSearchDialog(addsFeed: Boolean = false) {
        val current = state.value
        if ((addsFeed && !feedsEnabled) || !current.searchCanBeSaved) return
        setDialog(
            Dialog.SavePreset(
                mode = Dialog.SavePreset.Mode.CreateFromSearch,
                name = current.listing.query?.trim().orEmpty(),
                chronological = true,
                addsFeed = addsFeed,
            ),
        )
    }

    fun showUpdateCurrentPresetDialog() {
        if (!state.value.canSaveFilterDraft) return

        val preset = draftCustomPreset() ?: return

        setDialog(
            Dialog.SavePreset(
                mode = Dialog.SavePreset.Mode.UpdateFromCurrentState,
                presetId = preset.id,
                name = preset.name,
                chronological = preset.chronological,
            ),
        )
    }

    fun showEditPresetDialog(presetId: String) {
        val preset = presetHelper.customPreset(presetId) ?: return

        setDialog(
            Dialog.SavePreset(
                mode = Dialog.SavePreset.Mode.EditMetadata,
                presetId = preset.id,
                name = preset.name,
                chronological = preset.chronological,
            ),
        )
    }

    fun draftCustomPreset(): SourceFeedPreset? = presetHelper.customPreset(state.value.draftPresetId)

    /** The preset the draft stands for: the custom preset it was loaded from, or the built-in listing it equals. */
    fun draftPreset(): SourceFeedPreset? {
        val current = state.value
        return presetHelper.customPreset(current.draftPresetId)
            ?: presetHelper.builtInPreset(current.toSavedPresetState(current.defaultFilters).listingMode)
    }

    fun isDraftPresetChanged(): Boolean = draftCustomPreset()?.let(state.value::isDraftChangedFrom) == true

    fun feedPresets(): List<SourceFeedPreset> = presetHelper.feedPresets()

    fun applyPreset(presetId: String) {
        if (catalogSource == null) return
        val preset = feedPresets().firstOrNull { it.id == presetId } ?: return
        pagedFilterEdits.discard()
        viewModelScope.launchIO {
            val filters = freshResolvedFilters() ?: return@launchIO
            val defaults = filters.detachedCopy()
            val restoration = filters.restoreSnapshot(preset.filters)
            if (restoration.isCompatible && filters.validationIssues().isEmpty()) {
                browseFeedService.migratePresetFilters(preset, filters.snapshot())
            }
            pagedFilterBrowseSessions.retain(filters)
            state.update {
                it.withRepublishedDraftFilters(filters).copy(
                    defaultFilters = defaults,
                    draftMode = preset.listingMode,
                    draftQuery = preset.query,
                    draftPresetId = preset.id.takeIf(presetHelper::canDeletePreset),
                    filterResetPending = false,
                    repairIssues = restoration.issues,
                    repairNeedsSave = preset.filters.isNotEmpty() &&
                        (restoration.issues.isNotEmpty() || filters.validationIssues().isNotEmpty()),
                    filterState = FilterUiState.Ready,
                )
            }
        }
    }

    fun canDeletePreset(presetId: String): Boolean {
        return presetHelper.canDeletePreset(presetId)
    }

    fun removePreset(presetId: String) {
        if (!presetHelper.canDeletePreset(presetId)) return

        viewModelScope.launchIO { presetHelper.removePreset(presetId) }
        state.update {
            if (it.appliedCustomPresetId == presetId) {
                it.copy(appliedCustomPresetId = null)
            } else {
                it
            }
        }
    }

    fun hasPresetName(name: String, excludingPresetId: String? = null): Boolean {
        return presetHelper.hasPresetName(name, excludingPresetId)
    }

    fun savePreset(name: String, chronological: Boolean) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return

        val dialog = state.value.dialog as? Dialog.SavePreset ?: return
        when (dialog.mode) {
            Dialog.SavePreset.Mode.Create,
            Dialog.SavePreset.Mode.UpdateFromCurrentState,
            -> saveDraftPreset(dialog, trimmed, chronological)
            Dialog.SavePreset.Mode.CreateFromSearch -> saveSearchPreset(dialog, trimmed, chronological)
            Dialog.SavePreset.Mode.EditMetadata -> {
                val preset = presetHelper.customPreset(dialog.presetId) ?: return
                viewModelScope.launchIO {
                    presetHelper.savePreset(
                        preset.copy(
                            name = trimmed,
                            chronological = chronological,
                        ),
                    )
                }
                dismissPresetDialog()
            }
        }
    }

    /** Leaves the open [Dialog.SavePreset] for the filter sheet it was opened from, or for the screen. */
    fun dismissPresetDialog() {
        state.update {
            val dialog = it.dialog as? Dialog.SavePreset ?: return@update it
            it.copy(dialog = if (dialog.mode == Dialog.SavePreset.Mode.CreateFromSearch) null else Dialog.Filter)
        }
    }

    /**
     * Saves the filter sheet's draft as a new preset or into the one it came from, then returns to the sheet, or adds a
     * feed of the new preset where the dialog [Dialog.SavePreset.addsFeed].
     */
    private fun saveDraftPreset(dialog: Dialog.SavePreset, name: String, chronological: Boolean) {
        if (catalogSource == null || !state.value.canSaveFilterDraft) return
        val presetState = state.value.toSavedPresetState(state.value.defaultFilters)
        val presetId = if (dialog.mode == Dialog.SavePreset.Mode.UpdateFromCurrentState) {
            presetHelper.customPreset(dialog.presetId)?.id ?: return
        } else {
            UUID.randomUUID().toString()
        }
        viewModelScope.launchIO {
            val preset = SourceFeedPreset(
                id = presetId,
                sourceId = sourceId,
                name = name,
                listingMode = presetState.listingMode,
                chronological = chronological,
                query = presetState.query,
                filters = presetState.filters,
            )
            presetHelper.savePreset(preset)
            state.update {
                it.copy(
                    draftPresetId = preset.id,
                    repairNeedsSave = false,
                    dialog = if (dialog.addsFeed) null else Dialog.Filter,
                    filterState = FilterUiState.Ready,
                )
            }
            if (dialog.addsFeed) addFeed(preset)
        }
    }

    private fun saveSearchPreset(dialog: Dialog.SavePreset, name: String, chronological: Boolean) {
        val current = state.value
        if (catalogSource == null || !current.searchCanBeSaved) return
        val search = current.appliedPresetState
        val preset = SourceFeedPreset(
            id = UUID.randomUUID().toString(),
            sourceId = sourceId,
            name = name,
            listingMode = search.listingMode,
            chronological = chronological,
            query = search.query,
            filters = search.filters,
        )
        // The filter sheet names the new preset only while its draft is the search that was saved
        val draftIsSearch = !current.hasUnappliedFilterChanges
        viewModelScope.launchIO {
            presetHelper.savePreset(preset)
            if (dialog.addsFeed) addFeed(preset)
        }
        state.update {
            it.copy(
                dialog = null,
                draftPresetId = if (draftIsSearch) preset.id else it.draftPresetId,
            )
        }
    }

    private suspend fun addFeed(preset: SourceFeedPreset) {
        val feedId = browseFeedService.addFeed(
            sourceId,
            preset.id,
            sourceOffersFeeds =
            catalogSource?.offersFeeds == true,
        )
        _events.send(Event.FeedAdded(feedId))
    }

    // endregion

    fun dismissDialog() {
        setDialog(null)
    }

    override fun onCleared() {
        localTitles?.markSeen()
    }

    fun setToolbarQuery(query: String?) {
        state.update {
            val next = it.copy(toolbarQuery = query)
            if (query.isNullOrBlank()) next.withoutSearchedWord() else next
        }
    }

    private fun setDialog(dialog: Dialog?) {
        state.update { it.copy(dialog = dialog) }
    }

    private suspend fun showLibraryActionChooserOrHandle(entry: Entry) {
        if (selection == null && getLibraryEntries.await().isEmpty()) {
            handleLibraryAction(entry)
        } else {
            setDialog(Dialog.LibraryActionChooser(entry, offersMergeWith = mergeWith.offers(entry)))
        }
    }

    sealed class Listing(open val query: String?, open val filters: EntryFilterList) {
        data object Popular : Listing(query = CATALOGUE_POPULAR_QUERY, filters = EntryFilterList())
        data object Latest : Listing(query = CATALOGUE_LATEST_QUERY, filters = EntryFilterList())
        data class Search(
            override val query: String?,
            override val filters: EntryFilterList,
        ) : Listing(query = query, filters = filters)

        companion object {
            fun valueOf(query: String?): Listing {
                return when (query) {
                    CATALOGUE_POPULAR_QUERY -> Popular
                    CATALOGUE_LATEST_QUERY -> Latest
                    else -> Search(query = query, filters = EntryFilterList())
                }
            }
        }
    }

    sealed interface Event {
        /** A toolbar search ran with the applied filters while the editor still held other changes. */
        data object SearchKeptUnappliedFilters : Event

        /** A title its merged entry's source supplies can't leave the Library without that merged entry. */
        data class LockedInMerge(val memberTitle: String, val mergedEntryTitle: String) : Event

        data class FeedAdded(val feedId: String) : Event
    }

    sealed interface Dialog {
        data object Filter : Dialog

        data class SavePreset(
            val mode: Mode,
            val presetId: String? = null,
            val name: String = "",
            val chronological: Boolean,
            /** Whether saving adds a feed of the new preset too. */
            val addsFeed: Boolean = false,
        ) : Dialog {
            enum class Mode {
                Create,
                CreateFromSearch,
                EditMetadata,
                UpdateFromCurrentState,
            }
        }

        data class EntryPreview(val entryId: Long) : Dialog

        data class LibraryActionChooser(val entry: Entry, val offersMergeWith: Boolean) : Dialog

        data object CheckingDuplicates : Dialog

        data class RemoveEntry(val removal: LibraryRemoval) : Dialog

        data class DuplicateEntry(
            val entry: Entry,
            val duplicates: List<DuplicateEntryCandidate>,
        ) : Dialog

        data class MigrateEntry(val target: Entry, val current: Entry) : Dialog

        data class ChangeEntryCategory(
            val entries: List<Entry>,
            val initialSelection: List<CheckboxState<Category>>,
            val added: Category? = null,
        ) : Dialog
    }

    @Immutable
    data class State(
        val listing: Listing,
        val parkedSearch: Listing.Search? = null,
        val filters: EntryFilterList = EntryFilterList(),
        val filterRevision: Int = 0,
        val filterState: FilterUiState = FilterUiState.Uninitialized,
        val filterResetPending: Boolean = false,
        val appliedFiltersReady: Boolean = false,
        val defaultFilters: EntryFilterList = EntryFilterList(),
        val draftMode: FeedListingMode? = null,
        val draftQuery: String? = null,
        val draftPresetId: String? = null,
        val repairIssues: List<FilterRestoreIssue> = emptyList(),
        val repairNeedsSave: Boolean = false,
        val pendingFilterEdits: Int = 0,
        val toolbarQuery: String? = null,
        val appliedCustomPresetId: String? = null,
        val dialog: Dialog? = null,
    ) {
        val draftSearchQuery get() = if (draftMode != null) draftQuery else (listing as? Listing.Search)?.query
        val canSaveFilterDraft get() = filterState is FilterUiState.Ready &&
            pendingFilterEdits == 0 && repairIssues.isEmpty() &&
            filters.validationIssues().isEmpty()
        val isUserQuery get() = listing is Listing.Search && !listing.query.isNullOrEmpty()

        /**
         * Whether the source's filters can be edited: they loaded and there are some, or loading failed and the sheet
         * retries. Null until the first load ends.
         */
        val filtersOffered: Boolean? get() = when (val filterState = filterState) {
            FilterUiState.Ready -> defaultFilters.isNotEmpty()
            is FilterUiState.Error -> true
            is FilterUiState.Loading -> filterState.filtersOffered
            FilterUiState.Uninitialized -> null
            FilterUiState.Unavailable -> false
        }

        /** A search with no query and the source's default filters would save Popular under another name. */
        val searchCanBeSaved get() = listing is Listing.Search && appliedFiltersReady &&
            appliedPresetState.let { it.query != null || it.filters != defaultFilters.snapshot() }
    }
}

private fun CatalogViewModel.Listing.toFeatureListing(): EntryCatalogueListing {
    return when (this) {
        CatalogViewModel.Listing.Popular -> EntryCatalogueListing.Popular
        CatalogViewModel.Listing.Latest -> EntryCatalogueListing.Latest
        is CatalogViewModel.Listing.Search -> EntryCatalogueListing.Search(query.orEmpty(), filters)
    }
}

sealed interface FilterUiState {
    data object Uninitialized : FilterUiState

    /**
     * [filtersOffered] is what the load before this one found, so the catalogue's controls hold still while filters
     * reload; null on the first load.
     */
    data class Loading(val filtersOffered: Boolean?) : FilterUiState
    data object Ready : FilterUiState
    data class Error(val throwable: Throwable) : FilterUiState
    data object Unavailable : FilterUiState
}

internal fun initialCatalogState(listingQuery: String?): CatalogViewModel.State {
    return CatalogViewModel.State(
        listing = CatalogViewModel.Listing.valueOf(listingQuery),
    )
}

internal enum class BrowseLongPressOutcome {
    Handled,
    StartImmersive,
    OpenDetails,
}

internal fun resolveBrowseLongPressAction(
    priority: Collection<CustomPreferences.BrowseLongPressAction>,
    immersiveAvailable: Boolean,
    previewEnabled: Boolean,
    tapOpensContent: Boolean = false,
): CustomPreferences.BrowseLongPressAction {
    return sanitizeBrowseLongPressActionPriority(priority).first { action ->
        when (action) {
            CustomPreferences.BrowseLongPressAction.LIBRARY_ACTION -> true
            CustomPreferences.BrowseLongPressAction.PREVIEW -> previewEnabled
            CustomPreferences.BrowseLongPressAction.IMMERSIVE -> immersiveAvailable
            CustomPreferences.BrowseLongPressAction.OPEN_SERIES -> tapOpensContent
        }
    }
}
