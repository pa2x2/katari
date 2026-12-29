package eu.kanade.tachiyomi.ui.library

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.util.fastMap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import app.katari.core.common.entry.EntryStatus
import app.katari.core.common.utils.mutate
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.download.EntryBulkDownloadAction
import app.katari.entry.interactions.download.EntryBulkDownloadRequest
import app.katari.entry.interactions.download.EntryBulkDownloadResolutionResult
import app.katari.entry.interactions.download.EntryDownloadActionAvailability
import app.katari.entry.interactions.download.EntryDownloadActionFeature
import app.katari.entry.interactions.download.EntryDownloadActionRequest
import app.katari.entry.interactions.download.EntryDownloadMaintenanceFeature
import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import app.katari.entry.interactions.library.EntryLibraryFilterAvailability
import app.katari.entry.interactions.library.EntryLibraryFilterFeature
import app.katari.entry.interactions.library.EntryLibraryFilterKind
import app.katari.entry.interactions.library.EntryLibraryFilterPolicy
import app.katari.entry.interactions.library.EntryLibraryFilterRequest
import app.katari.entry.interactions.library.EntryLibraryFilterTarget
import app.katari.entry.interactions.library.membership.EntryLibraryMembershipFeature
import app.katari.entry.interactions.library.membership.EntryLibraryRemovalResult
import app.katari.entry.interactions.lifecycle.profile.EntryProfileMoveConflictResolution
import app.katari.entry.interactions.lifecycle.profile.EntryProfileMoveFeature
import app.katari.entry.interactions.lifecycle.profile.EntryProfileMovePreview
import app.katari.entry.interactions.lifecycle.profile.EntryProfileMoveRequest
import app.katari.entry.interactions.lifecycle.profile.EntryProfileMoveResult
import app.katari.entry.interactions.merge.EntryMergeFeature
import app.katari.entry.interactions.merge.EntryMergePreparationResult
import app.katari.entry.interactions.merge.EntryMergePrepareIntent
import app.katari.entry.interactions.merge.EntryMergeRejection
import app.katari.entry.interactions.migration.EntryMigrationFeature
import app.katari.entry.interactions.migration.EntryMigrationSelectionResult
import app.katari.entry.interactions.migration.EntryMigrationSubject
import app.katari.entry.interactions.navigation.EntryContinueFeature
import app.katari.entry.interactions.navigation.EntryContinueResult
import app.katari.entry.interactions.newchapters.EntryNewChapterAction
import app.katari.entry.interactions.newchapters.EntryNewChapterSharedChoice
import app.katari.entry.interactions.newchapters.EntryNewChaptersFeature
import app.katari.entry.interactions.presentation.EntryTypePresentationFeature
import app.katari.entry.interactions.state.EntryConsumptionFeature
import app.katari.entry.ui.library.RemovedMergedEntry
import app.katari.entry.ui.library.RemovedTitle
import app.katari.library.search.LibrarySearchMatcher
import app.katari.localtitle.LocalTitleKey
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.profiles.core.Profile
import app.katari.profiles.core.ProfileDatabase
import app.katari.profiles.core.ProfileManager
import app.katari.profiles.core.ProfileScopedStateEvent
import app.katari.profiles.core.ProfileStore
import app.katari.profiles.core.observeProfileScopedState
import app.katari.ui.di.AppUiScope
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactoryKey
import eu.kanade.core.preference.PreferenceMutableState
import eu.kanade.core.preference.asState
import eu.kanade.presentation.entry.DownloadAction
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.library.LibraryDownloadsDeletion
import eu.kanade.presentation.library.LibraryRemoval
import eu.kanade.presentation.library.components.LibraryDisplaySettings
import eu.kanade.presentation.library.components.LibraryToolbarTitle
import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.base.viewmodel.GatedStateViewModel
import eu.kanade.tachiyomi.ui.category.CategoryEditReturn
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import eu.kanade.tachiyomi.ui.entry.chapterwork.NewChapterWorkSetups
import eu.kanade.tachiyomi.ui.entry.marking.EntryChapters
import eu.kanade.tachiyomi.ui.entry.marking.EntryMarker
import eu.kanade.tachiyomi.ui.entry.merge.MergeEdit
import eu.kanade.tachiyomi.ui.entry.merge.MergeEdits
import eu.kanade.tachiyomi.ui.entry.merge.MergeSave
import eu.kanade.tachiyomi.ui.entry.merge.MergeWithFlow
import eu.kanade.tachiyomi.ui.entry.olderchapters.EntryOlderChapters
import eu.kanade.tachiyomi.ui.library.grouping.resolveLibraryPages
import eu.kanade.tachiyomi.ui.library.update.activeProfileState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.util.lang.debounceAfterFirst
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.pausedWhileUnsubscribed
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.interactor.GetLibraryEntries
import tachiyomi.domain.entry.interactor.SetEntryCategories
import tachiyomi.domain.entry.interactor.SetLibraryPinned
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryNewChapterModesRepository
import tachiyomi.domain.library.model.EntryRuleMode
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryGrouping
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.domain.library.model.LibraryItemKey
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.domain.library.model.effectiveLibrarySort
import tachiyomi.domain.library.random.LibraryRandomOrders
import tachiyomi.domain.library.random.LibraryShuffles
import tachiyomi.domain.library.random.libraryRandomOrderScope
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibrarySortKey
import tachiyomi.domain.library.service.LibraryUpdateQueue
import tachiyomi.domain.library.service.librarySortComparator
import tachiyomi.domain.library.update.model.LibraryUpdateState
import tachiyomi.domain.library.update.repository.LibraryUpdateRulesRepository
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.domain.source.service.EntrySourceDescriptionResolutionPort
import tachiyomi.domain.source.service.SourceInfoNames
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import tachiyomi.source.local.server.LocalTitlePlaces
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@AssistedInject
class LibraryViewModel(
    @Assisted private val savedState: SavedStateHandle,
    private val context: PlatformContext,
    private val getLibraryEntries: GetLibraryEntries,
    private val getCategories: GetCategories,
    private val getEntry: GetEntry,
    private val setLibraryPinned: SetLibraryPinned,
    private val setEntryCategories: SetEntryCategories,
    private val entryChapterRepository: EntryChapterRepository,
    private val libraryPreferences: LibraryPreferences,
    private val updateRulesRepository: LibraryUpdateRulesRepository,
    private val newChapterModes: EntryNewChapterModesRepository,
    private val newChaptersFeature: EntryNewChaptersFeature,
    private val chapterWorkPresentations: Set<ChapterWorkPresentation>,
    private val sourceManager: SourceManager,
    private val sourceNames: SourceInfoNames,
    private val entryTypePresentationFeature: EntryTypePresentationFeature,
    private val downloadRuntime: EntryDownloadRuntimeFeature,
    private val entryDownloadActionFeature: EntryDownloadActionFeature,
    private val downloadMaintenance: EntryDownloadMaintenanceFeature,
    private val olderChapters: EntryOlderChapters,
    private val entryMigrationFeature: EntryMigrationFeature,
    private val entryMergeFeature: EntryMergeFeature,
    private val mergeEdits: MergeEdits,
    mergeWithFactory: MergeWithFlow.Factory,
    private val entryLibraryMembershipFeature: EntryLibraryMembershipFeature,
    private val entryConsumptionFeature: EntryConsumptionFeature,
    private val marker: EntryMarker,
    private val entryLibraryFilterFeature: EntryLibraryFilterFeature,
    private val sourceDescriptions: EntrySourceDescriptionResolutionPort,
    private val profileStore: ProfileStore,
    private val profileDatabase: ProfileDatabase,
    private val profileManager: ProfileManager,
    private val activeProfileProvider: ActiveProfileProvider,
    private val entryProfileMoveFeature: EntryProfileMoveFeature,
    private val entryContinueFeature: EntryContinueFeature,
    private val libraryUpdateQueue: LibraryUpdateQueue,
    private val releasePeriodFilter: ReleasePeriodFilterAvailability,
    private val libraryShuffles: LibraryShuffles,
    private val localTitlePlaces: LocalTitlePlaces,
) : GatedStateViewModel<LibraryViewModel.State>(State(searchQuery = savedState[SEARCH_QUERY_KEY])) {

    @AssistedFactory
    @ViewModelAssistedFactoryKey(LibraryViewModel::class)
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ViewModelAssistedFactory {
        override fun create(extras: CreationExtras): LibraryViewModel = create(extras.createSavedStateHandle())

        fun create(savedState: SavedStateHandle): LibraryViewModel
    }

    private val libraryShownAt = MutableStateFlow<Long?>(null)

    val snackbarHostState = SnackbarHostState()

    val categoryEditReturn = CategoryEditReturn(viewModelScope, getCategories)

    val mergeWith: MergeWithFlow = mergeWithFactory.create(viewModelScope, onMerged = ::clearSelection)

    val moveEvents = Channel<MoveEvent>(Channel.BUFFERED)
    val removalEvents = Channel<RemovalEvent>(Channel.BUFFERED)

    /** The selected titles changed while their merge was open and can't be merged any more, so it closed unsaved. */
    val mergeLapsedEvents = Channel<Unit>(Channel.CONFLATED)
    private var moveInProgress = false
    private val pagePersistenceRequests = Channel<PagePersistenceRequest>(Channel.UNLIMITED)

    private val displayModeState = libraryPreferences.displayMode.asState(viewModelScope)
    private val displayMode by displayModeState
    val coverSize by libraryPreferences.coverSize.asState(viewModelScope)

    /** This profile's library update, whichever screen or schedule started it. */
    val updateState: StateFlow<LibraryUpdateState?> = libraryUpdateQueue.activeProfileState(activeProfileProvider)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    /** Random orders are judged as of the moment the library comes on screen; see [LibraryShuffles]. */
    fun onLibraryShown() {
        libraryShownAt.value = Clock.System.now().toEpochMilliseconds()
    }

    fun canContinue(type: EntryType): Boolean = entryContinueFeature.isApplicable(type)

    suspend fun continueEntry(context: PlatformContext, entry: Entry): EntryContinueResult =
        entryContinueFeature.continueEntry(context, entry)

    fun cancelUpdate() {
        viewModelScope.launchIO { libraryUpdateQueue.stop() }
    }

    init {
        viewModelScope.launchIO {
            for (request in pagePersistenceRequests) {
                val preferences = LibraryPreferences(profileStore.profileStore(request.profileId))
                if (preferences.lastUsedCategory.get() != request.pageIndex) {
                    preferences.lastUsedCategory.set(request.pageIndex)
                }
                if (preferences.lastUsedPageId.get() != request.pageId) {
                    preferences.lastUsedPageId.set(request.pageId)
                }
            }
        }
        mutableState.update { state ->
            state.copy(
                activePageIndex = libraryPreferences.lastUsedCategory.get(),
                chosenPageId = libraryPreferences.lastUsedPageId.get(),
            )
        }
        // An open dialog belongs to the profile it was opened in.
        profileStore.currentProfileIdFlow
            .distinctUntilChanged()
            .drop(1)
            .onEach {
                closeDialog()
                categoryEditReturn.forget()
                mergeWith.dismiss()
            }
            .launchIn(viewModelScope)
        gatedScope.launchIO {
            observeProfileScopedState(profileStore.currentProfileIdFlow) { profileId ->
                val scopedLibraryPreferences = LibraryPreferences(profileStore.profileStore(profileId))
                combine(
                    mutableState.map { it.searchQuery }.distinctUntilChanged().debounceAfterFirst(0.25.seconds),
                    getCategories.subscribeForProfile(profileId),
                    getLibraryItemsFlow(profileId),
                    observeLibraryFilterPreferences(scopedLibraryPreferences),
                    newChapterModes.subscribeLibraryByProfile(profileId).map { it.keys }.distinctUntilChanged(),
                ) { searchQuery, categories, library, itemPreferences, ownNewChapterChoices ->
                    val (turnedOff, favorites) = library.partition(LibraryItem::isHidden)
                    val showSystemCategory = favorites.any { it.categories.contains(0L) }
                    val categoryNamesById = categories.associate { it.id to it.name }
                    val searchMatcher = searchQuery?.let { query ->
                        LibrarySearchMatcher(
                            query = query,
                            categoryNamesById = categoryNamesById,
                        )
                    }
                    val filterResult = favorites.applyFilters(itemPreferences, ownNewChapterChoices)
                    val matching: (LibraryItem) -> Boolean = { searchMatcher?.matches(it) != false }
                    val shown = filterResult.items.mapTo(mutableSetOf(), LibraryItem::key)

                    LibraryData(
                        profileId = profileId,
                        isInitialized = true,
                        searchQuery = searchQuery,
                        showSystemCategory = showSystemCategory,
                        categories = categories,
                        favorites = filterResult.items.filter(matching),
                        finished = favorites.filter { it.unconsumedCount == 0L },
                        entryTypes = favorites.mapTo(mutableSetOf()) { it.entry.type },
                        filtering = LibraryFiltering(
                            filters = filterResult.activeFilters,
                            downloadedOnly = itemPreferences.globalFilterDownloaded,
                            availability = filterResult.availability,
                            hidden = if (filterResult.activeFilters.isEmpty()) {
                                emptyList()
                            } else {
                                favorites.filter { it.key !in shown && matching(it) }
                            },
                            hiddenBySources = turnedOff.count(matching),
                        ),
                    )
                }.distinctUntilChanged()
            }.collectLatest { event ->
                when (event) {
                    is ProfileScopedStateEvent.Reset -> {
                        val scopedLibraryPreferences = LibraryPreferences(
                            profileStore.profileStore(event.profileId),
                        )
                        mutableState.update { state ->
                            state.copy(
                                isLoading = true,
                                selection = emptySet(),
                                dialog = null,
                                libraryData = LibraryData(),
                                activePageIndex = scopedLibraryPreferences.lastUsedCategory.get(),
                                chosenPageId = scopedLibraryPreferences.lastUsedPageId.get(),
                                groupedFavorites = emptyList(),
                                pageItemsById = emptyMap(),
                            )
                        }
                        lastSelection = null
                    }
                    is ProfileScopedStateEvent.Value -> {
                        mutableState.update { state ->
                            state.copy(libraryData = event.value)
                        }
                    }
                }
            }
        }

        gatedScope.launchIO {
            profileStore.currentProfileIdFlow
                .distinctUntilChanged()
                .flatMapLatest { profileId ->
                    val scopedLibraryPreferences = LibraryPreferences(profileStore.profileStore(profileId))
                    observeGroupedLibraryPages(
                        libraryData = mutableState
                            .map { it.libraryData }
                            .filter { it.isInitialized && it.profileId == profileId }
                            .distinctUntilChanged(),
                        grouping = scopedLibraryPreferences.grouping.changes(),
                        sortingMode = scopedLibraryPreferences.sortingMode.changes(),
                        randomSort = combine(
                            scopedLibraryPreferences.randomOrders.changes(),
                            scopedLibraryPreferences.categorizedDisplaySettings.changes(),
                            libraryShownAt,
                            ::LibraryRandomSortState,
                        ),
                        applyGrouping = { data, grouping ->
                            resolveLibraryPages(
                                items = data.favorites,
                                categories = data.categories,
                                showSystemCategory = data.showSystemCategory,
                                grouping = grouping,
                                libraryTitle = context.stringResource(MR.strings.label_library),
                                entryTypeTitle = { entryType ->
                                    context.stringResource(
                                        entryType.entryTypePresentation(entryTypePresentationFeature).displayNameLabel,
                                    )
                                },
                            )
                        },
                        applySort = { pages, data, sortingMode, randomSort ->
                            // Judged again on every change rather than once per showing: a reader saves the
                            // title it finished only after the library is back on screen.
                            val orders = libraryShuffles.ordersFor(pages, data, sortingMode, randomSort)
                                .also { orders ->
                                    if (orders != randomSort.orders) {
                                        scopedLibraryPreferences.randomOrders.set(orders)
                                    }
                                }
                            pages.applySort(
                                favoritesById = data.favoritesById,
                                globalSort = sortingMode,
                                randomOrders = orders,
                                sortsSeparately = randomSort.sortsSeparately,
                            )
                        },
                    )
                }
                .collectLatest { groupedPages ->
                    mutableState.update { state ->
                        if (state.libraryData.profileId != groupedPages.profileId) return@update state

                        val activePageIndex = groupedPages.pages.resolveActivePageIndex(
                            chosenPageId = state.chosenPageId,
                            previousPage = state.activePage,
                            fallbackPageIndex = state.requestedActivePageIndex,
                            previousGrouping = state.grouping,
                            newGrouping = groupedPages.grouping,
                        )
                        state.copy(
                            isLoading = false,
                            groupedFavorites = groupedPages.pages,
                            displayedPagesSearchQuery = groupedPages.searchQuery,
                            displayedFiltering = groupedPages.filtering,
                            pageItemsById = groupedPages.itemsByPageId,
                            grouping = groupedPages.grouping,
                            activePageIndex = activePageIndex,
                        )
                    }
                }
        }

        combine(
            libraryPreferences.categoryTabs.changes(),
            libraryPreferences.categoryNumberOfItems.changes(),
            libraryPreferences.showContinueReadingButton.changes(),
        ) { a, b, c -> arrayOf(a, b, c) }
            .onEach { (showCategoryTabs, showEntryCount, showContinueButton) ->
                mutableState.update { state ->
                    state.copy(
                        showCategoryTabs = showCategoryTabs,
                        showEntryCount = showEntryCount,
                        showContinueButton = showContinueButton,
                    )
                }
            }
            .launchIn(viewModelScope)

        observeLibraryDisplaySettings(libraryPreferences)
            .onEach { displaySettings ->
                mutableState.update { state ->
                    state.copy(displaySettings = displaySettings)
                }
            }
            .launchIn(viewModelScope)
    }

    private fun List<LibraryItem>.applyFilters(
        preferences: LibraryFilterPreferences,
        ownNewChapterChoices: Set<Long>,
    ): AppliedLibraryFilters {
        val targets = map { item ->
            EntryLibraryFilterTarget(
                type = item.entry.type,
                isOnDevice = item.isOnDevice,
                hasUnconsumed = item.unconsumedCount?.let { it > 0 },
                hasStarted = item.hasStarted,
                hasBookmarks = item.hasBookmarks,
                isCompleted = item.entry.status == EntryStatus.COMPLETED,
                isOutsideReleasePeriod = item.entry.fetchInterval < 0,
                hasOwnNewChapterChoice = item.entry.id in ownNewChapterChoices,
            )
        }
        val result = entryLibraryFilterFeature.filter(
            EntryLibraryFilterRequest(
                targets = targets,
                policy = EntryLibraryFilterPolicy(
                    downloadedOnly = preferences.globalFilterDownloaded,
                    downloaded = preferences.filterDownloaded,
                    unconsumed = preferences.filterUnread,
                    notStarted = preferences.filterNotStarted,
                    bookmarked = preferences.filterBookmarked,
                    completed = preferences.filterCompleted,
                    outsideReleasePeriod = preferences.filterIntervalCustom,
                    outsideReleasePeriodEnabled = releasePeriodFilter.isOffered && preferences.skipOutsideReleasePeriod,
                    ownNewChapterChoice = preferences.filterOwnNewChapterChoice,
                ),
            ),
        )
        return AppliedLibraryFilters(
            items = result.includedTargetIndices.map(::get),
            activeFilters = result.activeFilters,
            availability = result.availability,
        )
    }

    private fun List<LibraryPage>.applySort(
        favoritesById: Map<LibraryItemKey, LibraryItem>,
        globalSort: LibrarySort,
        randomOrders: LibraryRandomOrders,
        sortsSeparately: Boolean,
    ): List<LibraryPage> {
        return map { page ->
            val sort = page.category.effectiveLibrarySort(globalSort)
            if (sort.type == LibrarySort.Type.Random) {
                val randomOrder = randomOrders.of(libraryRandomOrderScope(page.category, sortsSeparately))
                return@map page.copy(
                    itemIds = page.itemIds
                        .inRandomOrder(randomOrder.seed)
                        .prioritizePinned(favoritesById),
                    order = LibraryPageOrder(sort.type, sort.direction, randomOrder.seed),
                )
            }

            val comparator = librarySortComparator(sort)
            val itemsWithSortKeys = page.itemIds.mapNotNull { itemId ->
                favoritesById[itemId]?.let { item -> itemId to item.toLibrarySortKey() }
            }

            val sortedItemIds = itemsWithSortKeys
                .sortedWith { first, second -> comparator.compare(first.second, second.second) }
                .map { it.first }

            page.copy(
                itemIds = sortedItemIds.prioritizePinned(favoritesById),
                order = LibraryPageOrder(sort.type, sort.direction, randomSeed = null),
            )
        }
    }

    private fun LibraryItem.toLibrarySortKey(): LibrarySortKey {
        return LibrarySortKey(
            id = entry.id,
            title = entry.displayTitle,
            lastRead = lastRead,
            unreadCount = unconsumedCount,
            totalEntries = totalCount,
            latestUpload = latestUpload,
            entryFetchDate = entry.lastUpdate,
            dateAdded = entry.dateAdded,
            rating = entry.rating?.score,
        )
    }

    private fun getLibraryItemsFlow(profileId: Long): Flow<List<LibraryItem>> {
        val enrichedItems = combine(
            getLibraryEntries.subscribeWithHidden(profileId),
            downloadRuntime.changes.pausedWhileUnsubscribed(),
        ) { items, _ -> items }
            .reuseEnrichmentForPinUpdates { items -> items.enrichEntryItems() }
        return enrichedItems.flatMapLatest { initialItems ->
            observeLibraryDownloadCountUpdates(
                initialItems = initialItems,
                statusUpdates = downloadRuntime.statusUpdates(),
                calculateDownloadCount = { item -> item.calculateDownloadCount(downloadRuntime) },
            )
        }
    }

    private suspend fun List<LibraryItem>.enrichEntryItems(): List<LibraryItem> {
        val downloadCounts = downloadRuntime.downloadCounts(flatMap(LibraryItem::memberEntries))
        return map { item ->
            val singleSourceId = item.sources.singleOrNull()?.id
            item.copy(
                sources = item.sources.map { source ->
                    val displayInfo = sourceManager.getDisplayInfo(source.id)
                    source.copy(name = displayInfo.name, language = displayInfo.lang)
                },
                sourceItemOrientation = singleSourceId
                    ?.let { sourceDescriptions.describe(sourceManager.getOrStub(it)) }
                    ?.itemOrientation
                    ?: EntryItemOrientation.VERTICAL,
                isLocal = singleSourceId == LOCAL_SOURCE_ID,
                downloadCount = item.memberEntries.sumOf { downloadCounts[it.id] ?: 0 },
                keepsFiles = item.memberEntries.any {
                    it.source == LOCAL_SOURCE_ID && localTitlePlaces.keepsFiles(LocalTitleKey(it.type, it.url))
                },
            )
        }
    }

    /**
     * Queues the amount specified of unread chapters from the list of selected entries.
     */
    fun performDownloadAction(action: DownloadAction) {
        downloadBulkDownloadCandidates(action, mutableState.value.selectedLibraryItems)
        clearSelection()
    }

    private fun downloadBulkDownloadCandidates(action: DownloadAction, items: List<LibraryItem>) {
        viewModelScope.launchNonCancellable {
            val entries = getActionEntries(selectedActionEntryIds(items))
            val bulkAction = action.toEntryBulkDownloadAction()
            if (bulkAction.needsWholeChildList) olderChapters.finish(entries)
            entries.forEach { entry ->
                val result = entryDownloadActionFeature.resolveBulkDownloadCandidates(
                    EntryBulkDownloadRequest(
                        entry = entry,
                        action = bulkAction,
                        sourceIds = items.downloadSourceIdsFor(entry),
                    ),
                )
                if (result is EntryBulkDownloadResolutionResult.Candidates) {
                    val _ = entryDownloadActionFeature.download(entry, result.chapters)
                }
            }
        }
    }

    fun canDownloadSelection(action: DownloadAction = DownloadAction.UNREAD_CHAPTERS): Boolean {
        val state = mutableState.value
        val requests = state.selectedLibraryItems.map { item ->
            EntryDownloadActionRequest(item.entry.type, item.sourceIds)
        }
        return entryDownloadActionFeature.bulkAvailability(
            requests = requests,
            action = action.toEntryBulkDownloadAction(),
        ) == EntryDownloadActionAvailability.Available
    }

    /**
     * Marks selected entries' chapters/episodes read/watch status.
     */
    fun markReadSelection(read: Boolean) {
        val titles = mutableState.value.selectedLibraryItems.map { selectedActionEntryIds(listOf(it)) }
        marker.markTitles(viewModelScope, snackbarHostState, consumed = read) {
            val entries = getActionEntries(titles.flatten().distinct()).associateBy(Entry::id)
            titles.map { memberIds ->
                memberIds.mapNotNull(entries::get).mapNotNull { entry ->
                    entryChapterRepository.getChaptersByEntryIdAwait(entry.id)
                        .takeIf { it.isNotEmpty() }
                        ?.let { EntryChapters(entry, it) }
                }
            }
        }
        clearSelection()
    }

    fun setSelectionPinned() {
        val state = mutableState.value
        val profileId = state.libraryData.profileId ?: return
        val selectedItems = state.selectedLibraryItems
        val entryIds = selectedActionEntryIds(selectedItems)
        if (entryIds.isEmpty()) return
        val libraryPinned = state.selectionPinAction.libraryPinned ?: return
        clearSelection()
        viewModelScope.launchNonCancellable {
            setLibraryPinned.await(profileId, entryIds, libraryPinned)
        }
    }

    fun canSetConsumedSelection(): Boolean {
        return mutableState.value.selectedEntryTypes.any(entryConsumptionFeature::isApplicable)
    }

    fun removeEntries(removal: LibraryRemoval, removeDownloads: Boolean) {
        viewModelScope.launchNonCancellable {
            when (val result = entryLibraryMembershipFeature.remove(removal.question, removeDownloads)) {
                is EntryLibraryRemovalResult.Failed -> throw result.cause
                is EntryLibraryRemovalResult.LockedInMerge -> {
                    val locked = result.members.first()
                    removalEvents.send(
                        RemovalEvent.LockedInMerge(locked.member.displayTitle, locked.mergedEntry.displayTitle),
                    )
                }
                is EntryLibraryRemovalResult.Removed,
                EntryLibraryRemovalResult.NoChange,
                -> Unit
            }
        }
    }

    fun deleteDownloads(deletion: LibraryDownloadsDeletion) {
        viewModelScope.launchNonCancellable {
            deletion.entries.forEach { entry -> val _ = downloadMaintenance.removeEntryDownloads(entry) }
        }
    }

    /**
     * Bulk update categories of selected items using old and new common categories.
     */
    fun setEntryCategories(items: List<LibraryItem>, addCategories: List<Long>, removeCategories: List<Long>) {
        viewModelScope.launchNonCancellable {
            updateLibraryItemCategories(
                items = items,
                addCategories = addCategories,
                removeCategories = removeCategories,
                getCategoryIds = { entryId -> getCategories.await(entryId).map(Category::id) },
                setCategoryIds = setEntryCategories::await,
            )
        }
    }

    fun getDisplayMode(): PreferenceMutableState<LibraryDisplayMode> {
        return displayModeState
    }

    fun getRandomLibraryItemForCurrentPage(): LibraryItem? {
        val state = mutableState.value
        return state.getItemsForPageId(state.activePage?.id).randomOrNull()
    }

    fun getSourceDisplayName(sourceId: Long): String {
        return sourceNames.of(sourceId)
    }

    fun showSettingsDialog() {
        mutableState.update { it.copy(dialog = Dialog.SettingsSheet) }
    }

    private data class LastSelection(val pageId: String, val itemKey: LibraryItemKey)

    private var lastSelection: LastSelection? = null

    fun clearSelection() {
        lastSelection = null
        mutableState.update { it.copy(selection = setOf()) }
    }

    fun toggleSelection(page: LibraryPage, item: LibraryItem) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { set ->
                if (!set.remove(item.key)) set.add(item.key)
            }
            lastSelection = LastSelection(page.id, item.key).takeIf { item.key in newSelection }
            state.copy(selection = newSelection)
        }
    }

    /**
     * Selects all entries between and including the given item and the last pressed item from the
     * same group as the given item
     */
    fun toggleRangeSelection(page: LibraryPage, item: LibraryItem) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                val pageItems = state.getItemsForPageId(page.id)
                // A range is what lies between two titles on screen
                val shown = if (displayMode == LibraryDisplayMode.Shelf) pageItems.inShelfOrder() else pageItems
                val items = shown.fastMap { it.key }
                // The last item of the selection may belong to another page or have been deselected since
                val lastItemIndex = lastSelection
                    ?.takeIf { it.pageId == page.id && it.itemKey in list }
                    ?.let { items.indexOf(it.itemKey) }
                    ?: -1
                val currentItemIndex = items.indexOf(item.key)
                if (lastItemIndex == -1 || currentItemIndex == -1) {
                    list.add(item.key)
                    return@mutate
                }

                val selectionRange = if (lastItemIndex < currentItemIndex) {
                    lastItemIndex..currentItemIndex
                } else {
                    currentItemIndex..lastItemIndex
                }
                list.addAll(items.subList(selectionRange.first, selectionRange.last + 1))
            }
            lastSelection = LastSelection(page.id, item.key)
            state.copy(selection = newSelection)
        }
    }

    fun selectAll() {
        lastSelection = null
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                state.getItemsForPageId(state.activePage?.id).map { it.key }.let(list::addAll)
            }
            state.copy(selection = newSelection)
        }
    }

    fun invertSelection() {
        lastSelection = null
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                val itemIds = state.getItemsForPageId(state.activePage?.id).fastMap { it.key }
                val (toRemove, toAdd) = itemIds.partition { it in list }
                list.removeAll(toRemove)
                list.addAll(toAdd)
            }
            state.copy(selection = newSelection)
        }
    }

    fun clearFilters() {
        libraryPreferences.filters.forEach { it.set(TriState.DISABLED) }
    }

    fun turnOffDownloadedOnly() {
        libraryPreferences.downloadedOnly.set(false)
    }

    fun search(query: String?) {
        savedState[SEARCH_QUERY_KEY] = query
        mutableState.update { it.copy(searchQuery = query) }
    }

    /**
     * The pager settled on [index]. Settling on the page the model already shows is the pager following the model,
     * possibly to a fallback while a filter hides the chosen page, so only a different page is the user's choice.
     */
    fun onPageSettled(profileId: Long, index: Int) {
        val state = mutableState.value
        if (state.libraryData.profileId != profileId || state.coercedActivePageIndex == index) return
        val page = state.displayedPages.getOrNull(index) ?: return
        choosePage(profileId, page.id)
    }

    private fun choosePage(profileId: Long, pageId: String) {
        val newState = mutableState.updateAndGet { state ->
            val index = state.displayedPages.indexOfFirst { it.id == pageId }
            if (state.libraryData.profileId != profileId || index < 0) {
                state
            } else {
                state.copy(activePageIndex = index, chosenPageId = pageId)
            }
        }
        if (newState.libraryData.profileId != profileId || newState.activePage?.id != pageId) return

        pagePersistenceRequests.trySend(
            PagePersistenceRequest(
                profileId = profileId,
                pageIndex = newState.coercedActivePageIndex,
                pageId = pageId,
            ),
        )
    }

    fun openChangeCategoryDialog() {
        val state = mutableState.value
        val items = state.selection.mapNotNull { state.libraryData.favoritesById[it] }
        // Hide the default category because it has a different behavior than the ones from db.
        val categories = state.libraryData.categories.filter { it.id != 0L }
        viewModelScope.launchIO {
            val selection = prepareLibraryCategorySelection(items) { item ->
                categoriesForLibraryItem(item, getCategories::await)
            }
            val preselected = categories
                .map {
                    when (it) {
                        in selection.common -> CheckboxState.State.Checked(it)
                        in selection.mixed -> CheckboxState.TriState.Exclude(it)
                        else -> CheckboxState.State.None(it)
                    }
                }

            mutableState.update { it.copy(dialog = Dialog.ChangeCategory(items = items, preselected)) }
        }
    }

    fun leaveToEditCategories(items: List<LibraryItem>, picked: List<CheckboxState<Category>>) {
        categoryEditReturn.leave(picked, abandon = ::clearSelection) { selection, added ->
            mutableState.update { it.copy(dialog = Dialog.ChangeCategory(items, selection, added)) }
        }
    }

    fun openRemovalDialog() {
        val selectedItems = mutableState.value.selectedLibraryItems
        val entryIds = selectedActionEntryIds(selectedItems)
        viewModelScope.launchIO {
            val removal = LibraryRemoval(
                question = entryLibraryMembershipFeature.askRemoval(getActionEntries(entryIds)),
                names = selectedItems.map(LibraryItem::title),
                mergedEntries = selectedItems.filter(LibraryItem::isMerged).map { item ->
                    RemovedMergedEntry(
                        name = item.title,
                        titles = item.memberEntries.map { RemovedTitle(it, sourceNames.of(it)) },
                    )
                },
            )
            mutableState.update { it.copy(dialog = Dialog.Remove(removal)) }
        }
    }

    fun openDeleteDownloadsDialog() {
        val downloaded = mutableState.value.selectedLibraryItems.filter { it.downloadCount > 0 }
        viewModelScope.launchIO {
            val entries = getActionEntries(selectedActionEntryIds(downloaded))
            val deletion = LibraryDownloadsDeletion(
                entries = entries,
                names = downloaded.map(LibraryItem::title),
                count = downloaded.sumOf(LibraryItem::downloadCount),
                sharing = downloadMaintenance.sharing(entries),
            )
            mutableState.update { it.copy(dialog = Dialog.DeleteDownloads(deletion)) }
        }
    }

    val newChapterSetups by lazy { NewChapterWorkSetups(chapterWorkPresentations, viewModelScope) }

    fun openUpdatesDialog() {
        val entries = mutableState.value.selectedLibraryItems.map { it.entry }.distinctBy(Entry::id)
        viewModelScope.launchIO {
            val dialog = updatesDialog(entries, changed = false, downloadSetNote = null)
            mutableState.update { it.copy(dialog = dialog) }
        }
    }

    fun setUpdateMode(mode: EntryRuleMode) {
        val dialog = mutableState.value.dialog as? Dialog.Updates ?: return
        viewModelScope.launchIO {
            updateRulesRepository.setEntryMode(dialog.entries.map(Entry::id), mode)
            showUpdatesDialog(updatesDialog(dialog.entries, changed = true, downloadSetNote = dialog.downloadSetNote))
        }
    }

    fun setNewChapterMode(action: EntryNewChapterAction, mode: EntryRuleMode) {
        val dialog = mutableState.value.dialog as? Dialog.Updates ?: return
        viewModelScope.launchIO {
            val downloadSet = newChaptersFeature.setMode(dialog.entries, action, mode).isNotEmpty()
            val note = (action as? EntryNewChapterAction.Work)?.takeIf { downloadSet }?.let { work ->
                chapterWorkPresentations.firstOrNull { it.feature.kind == work.kind }?.downloadSetForNewChapters
            }
            val downloadSetNote = when {
                note != null -> note
                action == EntryNewChapterAction.Download -> null
                else -> dialog.downloadSetNote
            }
            showUpdatesDialog(updatesDialog(dialog.entries, changed = true, downloadSetNote = downloadSetNote))
            newChapterSetups.chosen(action, mode, dialog.entries)
        }
    }

    fun setUpNewChapterWork(kind: EntryChapterWorkKind) {
        val dialog = mutableState.value.dialog as? Dialog.Updates ?: return
        newChapterSetups.open(kind, dialog.entries)
    }

    fun chapterWork(kind: EntryChapterWorkKind): ChapterWorkPresentation? =
        chapterWorkPresentations.firstOrNull { it.feature.kind == kind }

    /** Closes the dialog, and the selection with it once the dialog changed the selected entries. */
    fun closeUpdatesDialog() {
        val changed = (mutableState.value.dialog as? Dialog.Updates)?.changed == true
        closeDialog()
        if (changed) clearSelection()
    }

    private suspend fun updatesDialog(
        entries: List<Entry>,
        changed: Boolean,
        downloadSetNote: StringResource?,
    ): Dialog.Updates {
        val modes = updateRulesRepository.getEntryModes()
        val newChapters = newChaptersFeature.sharedChoices(entries)
        newChapters.forEach { choice ->
            (choice.action as? EntryNewChapterAction.Work)?.let {
                newChapterSetups.watch(it.kind, entries, choice.mode)
            }
        }
        return Dialog.Updates(
            entries = entries,
            updateMode = entries.map { modes[it.id] ?: EntryRuleMode.FOLLOW_RULES }.distinct().singleOrNull(),
            newChapters = newChapters,
            changed = changed,
            downloadSetNote = downloadSetNote,
        )
    }

    private fun showUpdatesDialog(dialog: Dialog.Updates) {
        mutableState.update { state -> if (state.dialog is Dialog.Updates) state.copy(dialog = dialog) else state }
    }

    /** The selected entries to check for updates, clearing the selection as the check takes over. */
    fun takeSelectionForUpdate(): List<Long> {
        val entryIds = mutableState.value.selectedLibraryItems.map { it.entry.id }.distinct()
        clearSelection()
        return entryIds
    }

    val isProfileMoveOffered: Boolean
        get() = entryProfileMoveFeature.isOffered

    fun openMoveProfileDialog() {
        viewModelScope.launchIO {
            val sourceProfileId = profileStore.currentProfileId
            val profiles = availableMoveProfiles(
                profiles = profileManager.visibleProfiles.value,
                sourceProfileId = sourceProfileId,
                requiresUnlock = profileManager::profileRequiresUnlock,
            )
            if (profiles.isNotEmpty()) {
                mutableState.update { it.copy(dialog = Dialog.MoveProfile(profiles)) }
            }
        }
    }

    fun openMoveCategoryDialog(profile: Profile) {
        viewModelScope.launchIO {
            val categories = profileDatabase.getAllCategories(profile.id).filter { it.id != Category.UNCATEGORIZED_ID }
            mutableState.update { it.copy(dialog = Dialog.MoveCategory(profile, categories)) }
        }
    }

    fun prepareMoveToProfile(profile: Profile, destinationCategoryId: Long?) {
        if (moveInProgress) return
        val sourceProfileId = profileStore.currentProfileId
        val selectedIds = mutableState.value.selectedLibraryItems.map { it.entry.id }.distinct()
        if (selectedIds.isEmpty()) return
        moveInProgress = true
        viewModelScope.launchNonCancellable {
            try {
                require(profileStore.currentProfileId == sourceProfileId) {
                    "Active profile changed before the move"
                }
                val preview = entryProfileMoveFeature.preview(
                    EntryProfileMoveRequest(
                        sourceProfileId = sourceProfileId,
                        destinationProfileId = profile.id,
                        destinationCategoryId = destinationCategoryId,
                        selectedVisibleEntryIds = selectedIds,
                    ),
                )
                require(profileStore.currentProfileId == preview.request.sourceProfileId) {
                    "Active profile changed before the move"
                }
                if (preview.questions.isEmpty()) {
                    executeClaimedMove(profile, preview, emptyMap())
                } else {
                    mutableState.update {
                        it.copy(dialog = Dialog.MoveConflict(profile, preview, 0, emptyMap()))
                    }
                    moveInProgress = false
                }
            } catch (e: Exception) {
                mutableState.update { it.copy(dialog = null) }
                moveEvents.send(MoveEvent.Error)
                moveInProgress = false
            }
        }
    }

    fun resolveMoveConflict(resolution: EntryProfileMoveConflictResolution) {
        val dialog = mutableState.value.dialog as? Dialog.MoveConflict ?: return
        if (moveInProgress) return
        val conflict = dialog.preview.questions[dialog.conflictIndex]
        val resolutions = dialog.resolutions + (conflict.sourceEntry.id to resolution)
        val nextIndex = dialog.conflictIndex + 1
        if (nextIndex < dialog.preview.questions.size) {
            mutableState.update {
                it.copy(dialog = dialog.copy(conflictIndex = nextIndex, resolutions = resolutions))
            }
        } else {
            moveInProgress = true
            viewModelScope.launchNonCancellable {
                executeClaimedMove(dialog.profile, dialog.preview, resolutions)
            }
        }
    }

    private suspend fun executeClaimedMove(
        profile: Profile,
        preview: EntryProfileMovePreview,
        resolutions: Map<Long, EntryProfileMoveConflictResolution>,
    ) {
        try {
            val result = entryProfileMoveFeature.execute(preview, resolutions)
            clearSelection()
            mutableState.update { it.copy(dialog = null) }
            moveEvents.send(MoveEvent.Success(result, profile))
        } catch (e: Exception) {
            mutableState.update { it.copy(dialog = null) }
            moveEvents.send(MoveEvent.Error)
        } finally {
            moveInProgress = false
        }
    }

    fun canMigrateSelection(): Boolean {
        return migrationSubjects(mutableState.value) != null
    }

    fun selectedMigrationSubjects(): List<EntryMigrationSubject> {
        return migrationSubjects(mutableState.value).orEmpty()
    }

    /** Merge with…, for the one selected title. */
    fun startMergeWith() {
        val item = mutableState.value.selectedLibraryItems.singleOrNull() ?: return
        mergeWith.start(item.entry)
    }

    fun openMergeDialog() {
        val selectedItems = mutableState.value.selectedLibraryItems
        viewModelScope.launchIO {
            val editor = when (val result = prepareMerge(selectedItems)) {
                is EntryMergePreparationResult.Ready -> result.editor
                is EntryMergePreparationResult.Rejected -> {
                    val _ = showMergeRefused(result, selectedItems)
                    return@launchIO
                }
            }
            val edit = mergeEdits.open(editor) ?: return@launchIO
            mutableState.update { it.copy(dialog = Dialog.MergeEntry(selectedItems, edit)) }
        }
    }

    private suspend fun prepareMerge(selectedItems: List<LibraryItem>): EntryMergePreparationResult =
        entryMergeFeature.prepare(
            EntryMergePrepareIntent(selectedItems.flatMap(LibraryItem::memberEntries).distinctBy(Entry::id)),
        )

    /** Shows why [selectedItems] can't be merged, where [refusal] gives a reason worth telling; returns whether it did. */
    private fun showMergeRefused(
        refusal: EntryMergePreparationResult.Rejected,
        selectedItems: List<LibraryItem>,
    ): Boolean {
        if (refusal.reason.mergeRefusedMessage == null) return false
        val refusedItems = selectedItems.filter { item -> item.memberEntries.any { it.id in refusal.entryIds } }
        mutableState.update { it.copy(dialog = Dialog.MergeRefused(refusal.reason, refusedItems)) }
        return true
    }

    /** Takes the titles a refused merge named out of the selection. */
    fun deselectMergeRefused() {
        val dialog = mutableState.value.dialog as? Dialog.MergeRefused ?: return
        val keys = dialog.items.mapTo(mutableSetOf(), LibraryItem::key)
        mutableState.update { it.copy(selection = it.selection - keys, dialog = null) }
    }

    fun updateMergeEdit(edit: MergeEdit) {
        mutableState.update { state ->
            val dialog = state.dialog as? Dialog.MergeEntry ?: return@update state
            state.copy(dialog = dialog.copy(edit = edit))
        }
    }

    fun confirmMergeSelection() {
        val dialog = mutableState.value.dialog as? Dialog.MergeEntry ?: return
        viewModelScope.launchNonCancellable {
            when (val save = mergeEdits.save(dialog.edit) { prepareMerge(dialog.items) }) {
                is MergeSave.Saved -> {
                    clearSelection()
                    closeDialog()
                }
                is MergeSave.Open -> updateMergeEdit(save.edit)
                is MergeSave.Lapsed -> if (save.refusal?.let { showMergeRefused(it, dialog.items) } != true) {
                    closeDialog()
                    mergeLapsedEvents.trySend(Unit)
                }
            }
        }
    }

    fun closeDialog() {
        mutableState.update { it.copy(dialog = null) }
    }

    private suspend fun getActionEntries(entryIds: List<Long>): List<Entry> {
        return getEntry.await(entryIds)
    }

    sealed interface Dialog {
        data object SettingsSheet : Dialog
        data class ChangeCategory(
            val items: List<LibraryItem>,
            val initialSelection: List<CheckboxState<Category>>,
            val added: Category? = null,
        ) : Dialog

        /** The merge [items], the selected titles, make. */
        data class MergeEntry(val items: List<LibraryItem>, val edit: MergeEdit) : Dialog

        /** The selection can't be merged for [reason]; [items] are the selected titles it is about. */
        data class MergeRefused(val reason: EntryMergeRejection, val items: List<LibraryItem>) : Dialog

        data class Remove(val removal: LibraryRemoval) : Dialog

        data class DeleteDownloads(val deletion: LibraryDownloadsDeletion) : Dialog

        data class MoveProfile(val profiles: List<Profile>) : Dialog

        /**
         * @param updateMode the update mode every selected entry shares, or null when they differ.
         * @param changed whether a choice was made, which ends the selection when the dialog closes.
         * @param downloadSetNote says picking a kind of chapter work also set new chapters to download.
         */
        data class Updates(
            val entries: List<Entry>,
            val updateMode: EntryRuleMode?,
            val newChapters: List<EntryNewChapterSharedChoice>,
            val changed: Boolean,
            val downloadSetNote: StringResource?,
        ) : Dialog
        data class MoveCategory(val profile: Profile, val categories: List<Category>) : Dialog
        data class MoveConflict(
            val profile: Profile,
            val preview: EntryProfileMovePreview,
            val conflictIndex: Int,
            val resolutions: Map<Long, EntryProfileMoveConflictResolution>,
        ) : Dialog
    }

    sealed interface MoveEvent {
        data class Success(val result: EntryProfileMoveResult, val profile: Profile) : MoveEvent
        data object Error : MoveEvent
    }

    sealed interface RemovalEvent {
        data class LockedInMerge(val memberTitle: String, val mergedEntryTitle: String) : RemovalEvent
    }

    private data class AppliedLibraryFilters(
        val items: List<LibraryItem>,
        val activeFilters: Map<EntryLibraryFilterKind, TriState>,
        val availability: EntryLibraryFilterAvailability,
    )

    private fun migrationSubjects(state: State): List<EntryMigrationSubject>? {
        return when (
            val result = entryMigrationFeature.prepareSelection(state.selectedLibraryItems.map { it.entry })
        ) {
            is EntryMigrationSelectionResult.Ready -> result.subjects
            is EntryMigrationSelectionResult.Rejected -> null
        }
    }

    @Immutable
    data class LibraryData(
        val profileId: Long? = null,
        val isInitialized: Boolean = false,
        val showSystemCategory: Boolean = false,
        val categories: List<Category> = emptyList(),
        /** The search query [favorites] were narrowed by; lags the typed query by the search debounce. */
        val searchQuery: String? = null,
        val favorites: List<LibraryItem> = emptyList(),
        /** Entries with nothing left unread, before filters and search narrow the library. */
        val finished: List<LibraryItem> = emptyList(),
        /** Entry types in the whole library, before filters and search narrow it. */
        val entryTypes: Set<EntryType> = emptySet(),
        val filtering: LibraryFiltering = LibraryFiltering(),
    ) {
        val favoritesById by lazy { favorites.associateBy { it.key } }
    }

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val searchQuery: String? = null,
        val selection: Set<LibraryItemKey> = setOf(),
        val showCategoryTabs: Boolean = false,
        val showEntryCount: Boolean = false,
        val showContinueButton: Boolean = false,
        val displaySettings: LibraryDisplaySettings = LibraryDisplaySettings(),
        val dialog: Dialog? = null,
        val libraryData: LibraryData = LibraryData(),
        val grouping: LibraryGrouping = LibraryGrouping.default,
        private val activePageIndex: Int = 0,
        /** The page the user last picked; a fallback while it is hidden never replaces it. */
        internal val chosenPageId: String = "",
        private val groupedFavorites: List<LibraryPage> = emptyList(),
        /** The search query [displayedPages] were built for; lags the typed query while pages are regrouped. */
        val displayedPagesSearchQuery: String? = null,
        /** The filtering [displayedPages] were built under. */
        val displayedFiltering: LibraryFiltering = LibraryFiltering(),
        private val pageItemsById: Map<String, List<LibraryItem>> = emptyMap(),
    ) {
        val displayedPages: List<LibraryPage> = groupedFavorites

        val coercedActivePageIndex = activePageIndex.coerceIn(
            minimumValue = 0,
            maximumValue = displayedPages.lastIndex.coerceAtLeast(0),
        )

        val requestedActivePageIndex = activePageIndex

        val activePage: LibraryPage? = displayedPages.getOrNull(coercedActivePageIndex)

        val activeSortCategory: Category? = activePage?.category

        val isLibraryEmpty = libraryData.favorites.isEmpty() && libraryData.filtering.hidden.isEmpty()

        val selectionMode = selection.isNotEmpty()

        val selectedLibraryItems by lazy {
            selection
                .mapNotNull { libraryData.favoritesById[it] }
        }

        val selectedEntryTypes by lazy {
            selectedLibraryItems.map { it.entry.type }.toSet()
        }

        internal val selectionPinAction: LibraryPinSelectionAction
            get() {
                val selectedPinStates = selectedLibraryItems.map(LibraryItem::isPinned).toSet()
                return when (selectedPinStates.singleOrNull()) {
                    false -> LibraryPinSelectionAction.Pin
                    true -> LibraryPinSelectionAction.Unpin
                    null -> LibraryPinSelectionAction.Hidden
                }
            }

        /** A type badge on a page that already holds one type, or in a single-type library, only repeats the tab. */
        fun displaySettingsForPage(page: LibraryPage): LibraryDisplaySettings {
            val typeIsImplied = page.entryType != null || libraryData.entryTypes.size <= 1
            return if (typeIsImplied) displaySettings.copy(entryTypeBadge = false) else displaySettings
        }

        fun getItemsForPageId(pageId: String?): List<LibraryItem> {
            if (pageId == null) return emptyList()
            return pageItemsById[pageId].orEmpty()
        }

        fun getItemsForPage(page: LibraryPage): List<LibraryItem> {
            return pageItemsById[page.id].orEmpty()
        }

        fun getItemCountForPage(page: LibraryPage): Int? {
            return if (showEntryCount || !searchQuery.isNullOrEmpty()) page.itemIds.size else null
        }

        fun getToolbarTitle(defaultCategoryTitle: String, page: Int): LibraryToolbarTitle {
            val currentPage = displayedPages.getOrNull(page) ?: return LibraryToolbarTitle(page = null)
            val pageName = if (showCategoryTabs) null else currentPage.displayTitle(defaultCategoryTitle)
            val count = when {
                !showEntryCount -> null
                !showCategoryTabs -> getItemCountForPage(currentPage)
                // Whole library count
                else -> libraryData.favorites.size
            }
            return LibraryToolbarTitle(pageName, count)
        }
    }
}

internal enum class LibraryPinSelectionAction(val libraryPinned: Boolean?) {
    Pin(true),
    Unpin(false),
    Hidden(null),
}

internal fun observeGroupedLibraryPages(
    libraryData: Flow<LibraryViewModel.LibraryData>,
    grouping: Flow<LibraryGrouping>,
    sortingMode: Flow<LibrarySort>,
    randomSort: Flow<LibraryRandomSortState>,
    applyGrouping: (LibraryViewModel.LibraryData, LibraryGrouping) -> List<LibraryPage>,
    applySort: (
        pages: List<LibraryPage>,
        data: LibraryViewModel.LibraryData,
        sortingMode: LibrarySort,
        randomSort: LibraryRandomSortState,
    ) -> List<LibraryPage>,
): Flow<GroupedLibraryPages> {
    return combine(
        libraryData,
        grouping,
        sortingMode,
        randomSort,
    ) { data, grouping, sortingMode, randomSort ->
        val pages = applySort(applyGrouping(data, grouping), data, sortingMode, randomSort)
            .withTabItemCounts()
        GroupedLibraryPages(
            profileId = checkNotNull(data.profileId),
            searchQuery = data.searchQuery,
            filtering = data.filtering,
            grouping = grouping,
            pages = pages,
            itemsByPageId = pages.associate { page ->
                page.id to page.itemIds.mapNotNull(data.favoritesById::get)
            },
        )
    }
}

internal data class GroupedLibraryPages(
    val profileId: Long,
    val searchQuery: String?,
    val filtering: LibraryFiltering,
    val grouping: LibraryGrouping,
    val pages: List<LibraryPage>,
    val itemsByPageId: Map<String, List<LibraryItem>>,
)

private data class PagePersistenceRequest(
    val profileId: Long,
    val pageIndex: Int,
    val pageId: String,
)

internal fun availableMoveProfiles(
    profiles: List<Profile>,
    sourceProfileId: Long,
    requiresUnlock: (Long) -> Boolean,
): List<Profile> {
    return profiles
        .filter { it.id != sourceProfileId && !it.isArchived }
        .map { it.copy(requiresAuth = requiresUnlock(it.id)) }
}

internal fun selectedActionEntryIds(selection: List<LibraryItem>): List<Long> {
    return selection
        .flatMap(LibraryItem::memberEntryIds)
        .map(LibraryItemKey::id)
        .distinct()
}

internal fun List<LibraryItem>.downloadSourceIdsFor(entry: Entry): Set<Long> {
    return asSequence()
        .filter { item -> item.memberEntryIds.any { it.id == entry.id } }
        .flatMap { it.sourceIds }
        .toSet()
        .ifEmpty { setOf(entry.source) }
}

internal suspend fun updateLibraryItemCategories(
    items: List<LibraryItem>,
    addCategories: List<Long>,
    removeCategories: List<Long>,
    getCategoryIds: suspend (Long) -> List<Long>,
    setCategoryIds: suspend (Long, List<Long>) -> Unit,
) {
    val removed = removeCategories.toSet()
    selectedActionEntryIds(items).forEach { entryId ->
        val categoryIds = getCategoryIds(entryId)
            .subtract(removed)
            .plus(addCategories)
            .toList()
        setCategoryIds(entryId, categoryIds)
    }
}

private fun DownloadAction.toEntryBulkDownloadAction(): EntryBulkDownloadAction {
    return when (this) {
        DownloadAction.NEXT_1_CHAPTER -> EntryBulkDownloadAction.next(1)
        DownloadAction.NEXT_5_CHAPTERS -> EntryBulkDownloadAction.next(5)
        DownloadAction.NEXT_10_CHAPTERS -> EntryBulkDownloadAction.next(10)
        DownloadAction.NEXT_25_CHAPTERS -> EntryBulkDownloadAction.next(25)
        DownloadAction.UNREAD_CHAPTERS -> EntryBulkDownloadAction.unread
        DownloadAction.BOOKMARKED_CHAPTERS -> EntryBulkDownloadAction.bookmarked
    }
}

private const val SEARCH_QUERY_KEY = "searchQuery"
