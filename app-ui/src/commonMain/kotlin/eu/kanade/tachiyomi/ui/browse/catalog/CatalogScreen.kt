package eu.kanade.tachiyomi.ui.browse.catalog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.paging.LoadState
import app.katari.coverlayout.SourceCoverLayoutSettings
import app.katari.coverlayout.collectSourceLayout
import app.katari.coverlayout.rememberCoverLayoutAction
import app.katari.coverlayout.rememberSourceCoverSizing
import app.katari.entry.ui.library.ChangeCategoryDialog
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.navigation.AppBarExtension
import app.katari.presentation.kit.navigation.FullWindowContent
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.refresh.PullRefresh
import app.katari.sourcemigration.dialog.MigrateEntryDialog
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.core.util.ifSourcesLoaded
import eu.kanade.domain.source.model.SourceFeedPreset
import eu.kanade.presentation.browse.CatalogContent
import eu.kanade.presentation.browse.MissingSourceScreen
import eu.kanade.presentation.browse.components.BrowseEntryPreviewSheet
import eu.kanade.presentation.browse.components.BrowseFeedNameDialog
import eu.kanade.presentation.browse.components.CatalogEntryActionsMenu
import eu.kanade.presentation.browse.components.DeleteBrowsePresetDialog
import eu.kanade.presentation.browse.components.DuplicateDetectionLoadingDialog
import eu.kanade.presentation.browse.components.LooseLocalFilesNotice
import eu.kanade.presentation.browse.components.entryOpenLabel
import eu.kanade.presentation.browse.components.hasNoTitles
import eu.kanade.presentation.browse.components.localSourceGuide
import eu.kanade.presentation.browse.components.rememberLocalFolderContents
import eu.kanade.presentation.browse.immersive.rememberEntryImmersivePositionState
import eu.kanade.presentation.browse.listsSingleTitles
import eu.kanade.presentation.browse.loadedEntries
import eu.kanade.presentation.entry.components.DuplicateEntrySheet
import eu.kanade.presentation.library.LibraryRemovalDialog
import eu.kanade.presentation.more.settings.screen.BrowseLongPressActionsScreen
import eu.kanade.presentation.more.settings.screen.browse.singletitles.SourceSingleTitlesDialog
import eu.kanade.presentation.util.AssistContentScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.rememberSourceErrorPresentation
import eu.kanade.tachiyomi.ui.browse.catalog.local.LocalTitlesShown
import eu.kanade.tachiyomi.ui.browse.catalog.local.LocalTitlesShownToggles
import eu.kanade.tachiyomi.ui.browse.catalog.local.rememberLocalTitlesShown
import eu.kanade.tachiyomi.ui.browse.feed.FeedsTab
import eu.kanade.tachiyomi.ui.browse.immersive.EntryImmersiveViewModel
import eu.kanade.tachiyomi.ui.browse.source.browse.SourceFilterDialog
import eu.kanade.tachiyomi.ui.browse.source.browse.SourceFilterLoadError
import eu.kanade.tachiyomi.ui.browse.source.browse.filter.change.FilterChanges
import eu.kanade.tachiyomi.ui.browse.source.browse.filter.change.changeLabels
import eu.kanade.tachiyomi.ui.browse.source.browse.preset.SourceFilterPresetActions
import eu.kanade.tachiyomi.ui.browse.source.browse.preset.displayName
import eu.kanade.tachiyomi.ui.category.CategoryEditReturnEffect
import eu.kanade.tachiyomi.ui.category.CategoryScreen
import eu.kanade.tachiyomi.ui.entry.EntryScreen
import eu.kanade.tachiyomi.ui.entry.merge.MergeWithSheets
import eu.kanade.tachiyomi.ui.entry.open.rememberEntryOpener
import kotlinx.coroutines.launch
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.domain.source.model.CatalogListItem
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

data class CatalogScreen(
    val sourceId: Long,
    private val listingQuery: String?,
    /**
     * Opened from Add feed for a filtered feed: the filter sheet opens right away, its button adds the feed, and the
     * screen returns to Feeds showing it.
     */
    private val addsFeed: Boolean = false,
    /** The feed preset whose search and filters the screen opens with, from a feed's Open in source. */
    private val preset: SourceFeedPreset? = null,
    /** The genre the screen opens searching for, picked in the source's filters or, where they lack it, as text. */
    private val genre: String? = null,
) : Screen(), AssistContentScreen {

    private var assistUrl: String? = null

    override fun onProvideAssistUrl() = assistUrl

    @Composable
    override fun Content() {
        if (!ifSourcesLoaded()) {
            LoadingScreen()
            return
        }

        // What was last listed, so a search typed here is back when the system restores the page after ending the app
        var listed by rememberSaveable { mutableStateOf<String?>(null) }
        val viewModel = assistedMetroViewModel<CatalogViewModel, CatalogViewModel.Factory> {
            create(
                sourceId = sourceId,
                listingQuery = listed ?: listingQuery,
                initialGenre = genre.takeIf { listed == null },
                migrationEntryType = null,
                initialFilterSnapshot = preset?.filters.orEmpty(),
                initialPresetId = preset?.id,
                openFilterSheetOnStart = addsFeed,
                feedProfileId = null,
            )
        }
        val state by viewModel.state.collectAsState()
        LaunchedEffect(state.listing) { listed = state.listing.query }
        val feedsEnabled = viewModel.feedsEnabled

        val navigator = LocalNavigator.currentOrThrow
        val navigateUp: () -> Unit = {
            when {
                !state.isUserQuery && state.toolbarQuery != null -> viewModel.setToolbarQuery(null)
                else -> navigator.pop()
            }
        }

        val catalogSource = viewModel.catalogSource
        if (catalogSource == null) {
            MissingSourceScreen(
                source = viewModel.sourceDisplayInfo,
                navigateUp = navigateUp,
            )
            return
        }

        val opener = rememberEntryOpener()
        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current
        val snackbarHostState = remember { SnackbarHostState() }
        val graph = LocalAppUiGraph.current
        val webViewDestination = remember { graph.webViewDestination }
        val sourcePreferencesDestination = remember { graph.sourcePreferencesDestination }

        val catalogList = viewModel.catalogPagerFlowFlow.collectAsLazyPagingItems()
        val isLocalSource = sourceId == LOCAL_SOURCE_ID
        val localFolder = if (isLocalSource) {
            rememberLocalFolderContents(loading = catalogList.loadState.refresh is LoadState.Loading)
        } else {
            null
        }
        val placesShown by rememberLocalTitlesShown(viewModel.localTitles)
        val selectedIds by rememberSelectedIds(viewModel.selection)
        val openLocalSourceGuide = localSourceGuide()
        CatalogScreenEventsEffect(
            viewModel = viewModel,
            snackbarHostState = snackbarHostState,
            onFeedAdded = if (addsFeed) {
                { feedId ->
                    FeedsTab.showAddedFeed(feedId)
                    navigator.pop()
                }
            } else {
                null
            },
        )
        var presetPendingDeletion by rememberSaveable { mutableStateOf<String?>(null) }
        var filterFocusPath by remember { mutableStateOf<List<Int>?>(null) }
        var immersiveMode by rememberSaveable(sourceId) { mutableStateOf(false) }
        val immersivePositionState = rememberEntryImmersivePositionState(resetKey = state.listing)
        val immersiveAvailable = viewModel.isImmersiveSourceAvailable
        val immersiveModel = metroViewModel<EntryImmersiveViewModel>(key = "catalog-immersive-$sourceId")

        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = immersiveMode,
            onBackCompleted = { immersiveMode = false },
        )
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = selectedIds.isNotEmpty(),
            onBackCompleted = { viewModel.selection?.clear() },
        )

        LaunchedEffect(immersiveAvailable) {
            if (!immersiveAvailable) immersiveMode = false
        }

        val onWebViewClick = viewModel.homeUrl?.takeIf { webViewDestination.isAvailable }?.let { url ->
            {
                navigator.push(
                    webViewDestination.screen(
                        url = url,
                        title = viewModel.sourceName,
                        sourceId = sourceId,
                        headers = emptyMap(),
                    ),
                )
            }
        }

        val onSettingsClick = if (sourcePreferencesDestination.isAvailable(sourceId)) {
            {
                navigator.push(sourcePreferencesDestination.screen(sourceId))
            }
        } else {
            null
        }

        LaunchedEffect(feedsEnabled, state.dialog) {
            if (!feedsEnabled && (state.dialog as? CatalogViewModel.Dialog.SavePreset)?.addsFeed == true) {
                viewModel.dismissDialog()
            }
        }

        LaunchedEffect(viewModel.homeUrl) {
            assistUrl = viewModel.homeUrl
        }

        val appliedSearch = state.listing as? CatalogViewModel.Listing.Search ?: state.restorableSearch
        val appliedFilterChanges = remember(appliedSearch, state.filterRevision) {
            appliedSearch?.let { FilterChanges.of(it.filters, state.defaultFilters) } ?: FilterChanges.Empty
        }
        val appliedFilterLabels = remember(appliedSearch, state.filterRevision) {
            appliedSearch?.let { changeLabels(it.filters, state.defaultFilters) }.orEmpty()
        }

        if (immersiveMode) {
            FullWindowContent(Modifier.fillMaxSize()) {
                CatalogImmersiveContent(
                    catalogList = catalogList,
                    immersiveModel = immersiveModel,
                    sourceId = sourceId,
                    sourceName = viewModel.sourceName,
                    snackbarHostState = snackbarHostState,
                    onExitImmersive = { immersiveMode = false },
                    onEntryClick = { navigator.push(EntryScreen(it.id, fromSource = true)) },
                    onLibraryAction = viewModel::chooseLibraryAction,
                    libraryMenu = { CatalogImmersiveLibraryMenu(viewModel, it) },
                    positionState = immersivePositionState,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            var showSingleTitles by rememberSaveable { mutableStateOf(false) }
            if (showSingleTitles) {
                SourceSingleTitlesDialog(
                    sourceId = sourceId,
                    sourceName = viewModel.sourceName,
                    onDismissRequest = { showSingleTitles = false },
                )
            }
            val listsSingleTitles = catalogList.listsSingleTitles()
            val layout by collectSourceLayout(viewModel.sourcePreferences, sourceId)
            val sizing = rememberSourceCoverSizing(viewModel.sourcePreferences, sourceId, layout)
            val displayAction = rememberCoverLayoutAction(layout.displayMode) {
                SourceCoverLayoutSettings(
                    preferences = viewModel.sourcePreferences,
                    sourceId = sourceId,
                    sourceName = viewModel.sourceName,
                    layout = layout,
                    sizing = sizing,
                )
            }
            Scaffold(
                frame = ScreenFrame.Covers,
                topBar = {
                    Column {
                        CatalogToolbar(
                            title = viewModel.sourceName,
                            selection = viewModel.selection?.let { selection ->
                                CatalogToolbarSelection(
                                    count = selectedIds.size,
                                    onSelectAll = { selection.select(catalogList.loadedEntries()) },
                                    onCancel = selection::clear,
                                )
                            },
                            searchQuery = state.toolbarQuery,
                            onSearchQueryChange = viewModel::setToolbarQuery,
                            displayAction = displayAction,
                            navigateUp = navigateUp,
                            onWebViewClick = onWebViewClick,
                            onSettingsClick = onSettingsClick,
                            onGuideClick = openLocalSourceGuide.takeIf { isLocalSource },
                            onLongPressActionsClick = {
                                navigator.push(BrowseLongPressActionsScreen(sourceId))
                            },
                            onSingleTitlesClick = { showSingleTitles = true }.takeIf { listsSingleTitles },
                            onSearch = viewModel::search,
                            onSaveSearch = { viewModel.showSaveSearchDialog() }.takeIf { state.searchCanBeSaved },
                            onAddSearchAsFeed = { viewModel.showSaveSearchDialog(addsFeed = true) }.takeIf {
                                feedsEnabled && state.searchCanBeSaved
                            },
                            onEnterImmersive = if (immersiveAvailable) {
                                { immersiveMode = true }
                            } else {
                                null
                            },
                            onRefresh = catalogList::refresh,
                            refreshEnabled = catalogList.loadState.refresh !is LoadState.Loading,
                        )

                        AppBarExtension(actionMode = selectedIds.isNotEmpty()) {
                            CatalogListingControls(
                                listing = state.listing,
                                supportsLatest = viewModel.supportsLatest,
                                searchButton = state.searchButton(appliedFilterChanges.total.changed),
                                onListingChange = viewModel::setListing,
                                onSearchButtonClick = viewModel::onSearchButtonClick,
                            )
                        }
                        placesShown?.let { shown ->
                            AppBarExtension(actionMode = selectedIds.isNotEmpty()) {
                                LocalTitlesShownToggles(shown, onShow = { viewModel.localTitles?.show(it) })
                            }
                        }
                        localFolder?.looseFiles?.size?.takeIf { it > 0 }?.let { count ->
                            AppBarExtension(actionMode = selectedIds.isNotEmpty()) { LooseLocalFilesNotice(count) }
                        }
                        if (state.listing is CatalogViewModel.Listing.Search && appliedFilterLabels.isNotEmpty()) {
                            AppBarExtension(actionMode = selectedIds.isNotEmpty()) {
                                CatalogAppliedFilterChips(
                                    labels = appliedFilterLabels,
                                    unused = !viewModel.textSearchUsesFilters &&
                                        !(state.listing as? CatalogViewModel.Listing.Search)?.query.isNullOrBlank(),
                                    onOpenFilters = {
                                        filterFocusPath = it.path
                                        viewModel.openFilterSheet()
                                    },
                                    onRemove = { viewModel.removeAppliedFilter(it.path) },
                                )
                            }
                        }
                    }
                },
                bottomBar = {
                    CatalogSelectionBar(
                        visible = selectedIds.isNotEmpty(),
                        onAddToLibrary = viewModel::addSelectionToLibrary,
                    )
                },
                snackbarHostState = snackbarHostState,
            ) { paddingValues ->
                PullRefresh(
                    refreshing = catalogList.itemCount > 0 && catalogList.loadState.refresh is LoadState.Loading,
                    enabled = catalogList.loadState.refresh !is LoadState.Loading,
                    onRefresh = catalogList::refresh,
                    modifier = Modifier.fillMaxSize(),
                    indicatorPadding = paddingValues,
                ) {
                    CatalogContent(
                        catalogList = catalogList,
                        sourceId = sourceId,
                        localFoldersEmpty = localFolder?.let {
                            if (placesShown == LocalTitlesShown.ON_THIS_DEVICE) {
                                it.titleDirectories.isEmpty()
                            } else {
                                it.hasNoTitles()
                            }
                        },
                        selectedIds = selectedIds,
                        sizing = sizing,
                        displayMode = layout.displayMode,
                        sourceItemOrientation = viewModel.sourceItemOrientation,
                        showsTypeBadge = viewModel.showsTypeBadge,
                        snackbarHostState = snackbarHostState,
                        contentPadding = paddingValues,
                        onItemClick = { item ->
                            if (selectedIds.isEmpty()) {
                                opener.open(item.entry, fromSource = true)
                            } else {
                                viewModel.selection?.toggle(item.entry)
                            }
                        },
                        onItemLongClick = { item ->
                            if (selectedIds.isNotEmpty()) {
                                viewModel.selection?.toggle(item.entry)
                                return@CatalogContent
                            }
                            scope.launch {
                                val outcome = withIOContext {
                                    viewModel.onItemLongClick(item)
                                }
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (outcome == BrowseLongPressOutcome.OpenDetails) {
                                    navigator.push(EntryScreen(item.entry.id, fromSource = true))
                                }
                                if (outcome == BrowseLongPressOutcome.StartImmersive) {
                                    val selectedIndex = (0 until catalogList.itemCount).firstOrNull { index ->
                                        val candidate = catalogList.peek(index)?.value
                                        candidate?.id == item.id && candidate.entryType == item.entryType
                                    }
                                    selectedIndex?.let(immersivePositionState::updateItemIndex)
                                    immersiveMode = true
                                }
                            }
                        },
                        itemMenu = { item ->
                            val chooser = state.dialog as? CatalogViewModel.Dialog.LibraryActionChooser
                            if (chooser != null && chooser.entry.id == item.id) {
                                val entryItem = CatalogListItem.EntryItem(
                                    chooser.entry,
                                    viewModel.sourceItemOrientation,
                                )
                                CatalogEntryActionsMenu(
                                    favorite = chooser.entry.favorite,
                                    onDismissRequest = viewModel::dismissDialog,
                                    onLibraryAction = {
                                        viewModel.dismissDialog()
                                        viewModel.confirmBrowseLibraryAction(entryItem)
                                    },
                                    onMergeWith = { viewModel.showMergeTargetPicker(entryItem) }
                                        .takeIf { chooser.offersMergeWith },
                                    openLabel = entryOpenLabel(chooser.entry),
                                    onOpen = {
                                        viewModel.dismissDialog()
                                        navigator.push(EntryScreen(chooser.entry.id, fromSource = true))
                                    },
                                    onSelect = viewModel.selection?.takeUnless { chooser.entry.favorite }
                                        ?.let { selection ->
                                            {
                                                viewModel.dismissDialog()
                                                selection.toggle(chooser.entry)
                                            }
                                        },
                                )
                            }
                        },
                        onWebViewClick = onWebViewClick,
                        onSettingsClick = onSettingsClick,
                        positionState = immersivePositionState,
                    )
                }
            }
        }

        MergeWithSheets(viewModel.mergeWith, snackbarHostState)
        CategoryEditReturnEffect(viewModel.categoryEditReturn)
        val onDismissRequest = viewModel::dismissDialog
        val draftPreset = viewModel.draftPreset()
        when (val dialog = state.dialog) {
            is CatalogViewModel.Dialog.Filter -> {
                val errors = rememberSourceErrorPresentation(sourceId, onFixed = viewModel::retryFilterLoad)
                val presetChanged = viewModel.isDraftPresetChanged()
                SourceFilterDialog(
                    onDismissRequest = {
                        filterFocusPath = null
                        onDismissRequest()
                    },
                    filters = state.filters,
                    defaultFilters = state.defaultFilters,
                    filterRevision = state.filterRevision,
                    isLoading = state.filterState is FilterUiState.Loading,
                    error = (state.filterState as? FilterUiState.Error)?.throwable?.let {
                        SourceFilterLoadError(errors.message(it), errors.fixAction(it))
                    },
                    presetActions = SourceFilterPresetActions(
                        presets = viewModel.feedPresets(),
                        currentPresetId = draftPreset?.id,
                        currentPresetName = draftPreset?.displayName(),
                        currentPresetChanged = presetChanged,
                        onApply = viewModel::applyPreset,
                        onEdit = viewModel::showEditPresetDialog,
                        onDelete = { presetPendingDeletion = it },
                        canDelete = viewModel::canDeletePreset,
                        onSaveAsNew = { viewModel.showSavePresetDialog() },
                        onUpdateCurrent = if (presetChanged) viewModel::showUpdateCurrentPresetDialog else null,
                    ),
                    focusPath = filterFocusPath,
                    onReset = { viewModel.resetFilters(leavesPreset = true) },
                    onResetGroup = viewModel::resetFilterGroup,
                    pendingFilterEdits = state.pendingFilterEdits,
                    draftQuery = state.draftSearchQuery,
                    queryIgnoresFilters = !viewModel.textSearchUsesFilters,
                    onEditPagedItem = viewModel::editPagedFilterItem,
                    onFilter = if (addsFeed) {
                        {
                            viewModel.showSavePresetDialog(addsFeed = true)
                            false
                        }
                    } else {
                        viewModel::applyDraftFilters
                    },
                    applyLabel = stringResource(if (addsFeed) MR.strings.browse_feed_add else MR.strings.action_apply),
                    repairIssues = state.repairIssues,
                    repairNeedsSave = state.repairNeedsSave,
                    onResolveIssue = viewModel::resolvePresetIssue,
                    onSaveRepair = viewModel::saveDraftToPreset,
                    hasUnappliedChanges = state.hasUnappliedFilterChanges,
                    onUpdate = viewModel::setFilters,
                    onRequestSuggestions = viewModel::filterSuggestions,
                    onRequestPagedFilterItems = viewModel::pagedFilterItems,
                    onRequestPagedFilterNavigation = viewModel::pagedFilterNavigation,
                    pagedFilterBrowseSession = viewModel::pagedFilterBrowseSession,
                    onRetry = viewModel::retryFilterLoad,
                )
            }
            is CatalogViewModel.Dialog.SavePreset -> {
                BrowseFeedNameDialog(
                    title = when {
                        dialog.addsFeed -> MR.strings.browse_feed_add
                        else -> when (dialog.mode) {
                            CatalogViewModel.Dialog.SavePreset.Mode.Create,
                            CatalogViewModel.Dialog.SavePreset.Mode.CreateFromSearch,
                            -> MR.strings.browse_feed_save_preset
                            CatalogViewModel.Dialog.SavePreset.Mode.EditMetadata -> MR.strings.action_edit
                            CatalogViewModel.Dialog.SavePreset.Mode.UpdateFromCurrentState ->
                                MR.strings.browse_feed_update_preset
                        }
                    },
                    confirmLabel = if (dialog.addsFeed) MR.strings.action_add else MR.strings.action_save,
                    initialValue = dialog.name,
                    initialChronological = dialog.chronological,
                    forFeeds = feedsEnabled,
                    duplicateName = { name ->
                        viewModel.hasPresetName(name, excludingPresetId = dialog.presetId)
                    },
                    onDismissRequest = viewModel::dismissPresetDialog,
                    onConfirm = viewModel::savePreset,
                )
            }
            is CatalogViewModel.Dialog.EntryPreview -> {
                BrowseEntryPreviewSheet(
                    entryId = dialog.entryId,
                    onLibraryAction = viewModel::confirmBrowseLibraryAction,
                    onMergeAction = viewModel::showMergeTargetPicker,
                    onOpenEntry = {
                        onDismissRequest()
                        navigator.push(EntryScreen(it, fromSource = true))
                    },
                    onDismissRequest = onDismissRequest,
                )
            }
            // Drawn where it was opened from, the catalogue cell or the immersive view's library button, so the menu anchors
            // there.
            is CatalogViewModel.Dialog.LibraryActionChooser -> Unit
            CatalogViewModel.Dialog.CheckingDuplicates -> DuplicateDetectionLoadingDialog()
            is CatalogViewModel.Dialog.RemoveEntry -> {
                LibraryRemovalDialog(
                    removal = dialog.removal,
                    onDismissRequest = onDismissRequest,
                    onConfirm = { removeDownloads -> viewModel.removeFromLibrary(dialog.removal, removeDownloads) },
                )
            }
            is CatalogViewModel.Dialog.DuplicateEntry -> {
                DuplicateEntrySheet(
                    duplicates = dialog.duplicates,
                    onDismissRequest = onDismissRequest,
                    onConfirm = {
                        viewModel.addFavorite(
                            CatalogListItem.EntryItem(dialog.entry, viewModel.sourceItemOrientation),
                        )
                    },
                    onOpenEntry = { navigator.push(EntryScreen(it.id, fromSource = true)) },
                    onMigrate = {
                        viewModel.showMigrateEntryDialog(current = it, target = dialog.entry)
                    },
                    onMerge = { viewModel.mergeWith.startWith(dialog.entry, it) },
                )
            }
            is CatalogViewModel.Dialog.ChangeEntryCategory -> {
                ChangeCategoryDialog(
                    initialSelection = dialog.initialSelection,
                    added = dialog.added,
                    onDismissRequest = onDismissRequest,
                    onEditCategories = { picked ->
                        viewModel.leaveToEditCategories(dialog.entries, picked)
                        navigator.push(CategoryScreen())
                    },
                    onConfirm = { include, _ ->
                        viewModel.addFavorites(dialog.entries, include)
                    },
                )
            }
            is CatalogViewModel.Dialog.MigrateEntry -> {
                MigrateEntryDialog(
                    current = dialog.current,
                    target = dialog.target,
                    onClickTitle = { navigator.push(EntryScreen(dialog.current.id, fromSource = true)) },
                    onDismissRequest = onDismissRequest,
                    onComplete = {
                        viewModel.dismissDialog()
                        navigator.push(EntryScreen(dialog.target.id, fromSource = true))
                    },
                )
            }
            null -> {}
        }

        presetPendingDeletion
            ?.let { presetId -> viewModel.feedPresets().firstOrNull { it.id == presetId } }
            ?.let { preset ->
                DeleteBrowsePresetDialog(
                    presetName = preset.displayName(),
                    onDismissRequest = { presetPendingDeletion = null },
                    onConfirm = { viewModel.removePreset(preset.id) },
                )
            }
    }
}
