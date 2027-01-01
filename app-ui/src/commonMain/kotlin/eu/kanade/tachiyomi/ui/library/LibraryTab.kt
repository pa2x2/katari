package eu.kanade.tachiyomi.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.core.common.HomeScreenTabs
import app.katari.core.platform.currentPlatformContext
import app.katari.coverlayout.rememberCoverLayoutAction
import app.katari.entry.ui.library.ChangeCategoryDialog
import app.katari.library.search.namesOnlySource
import app.katari.missingextensions.ui.AskedUninstallsNotice
import app.katari.missingextensions.ui.MissingExtensionsLibraryNotice
import app.katari.missingextensions.ui.MissingExtensionsSheet
import app.katari.missingextensions.ui.OtherDeviceExtensionsLibraryNotice
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.layout.FramedContent
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.layout.rememberCoverSizing
import app.katari.presentation.kit.navigation.HideDocksForSelection
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.selection.ItemSelection
import app.katari.presentation.kit.selection.SelectableItems
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.profiles.ui.switcher.switchToProfile
import app.katari.sourcemigration.config.MigrationConfigScreen
import app.katari.sync.ui.firstsync.LibraryComingScreen
import app.katari.sync.ui.page.SyncScreen
import app.katari.sync.ui.status.rememberSyncStatus
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.TabOptions
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.entry.DownloadAction
import eu.kanade.presentation.entry.components.MergeEditorSheet
import eu.kanade.presentation.entry.selectionEntryTypePresentation
import eu.kanade.presentation.filter.HiddenBySourcesScreen
import eu.kanade.presentation.library.DeleteLibraryDownloadsDialog
import eu.kanade.presentation.library.EmptyLibraryScreen
import eu.kanade.presentation.library.LibraryRemovalDialog
import eu.kanade.presentation.library.MoveEntriesCategoryDialog
import eu.kanade.presentation.library.MoveEntriesConflictDialog
import eu.kanade.presentation.library.MoveEntriesProfileDialog
import eu.kanade.presentation.library.components.LibraryBottomActionMenu
import eu.kanade.presentation.library.components.LibraryContent
import eu.kanade.presentation.library.components.LibraryScrollToTopTarget
import eu.kanade.presentation.library.components.LibraryToolbar
import eu.kanade.presentation.library.components.LibraryUpdatesSheet
import eu.kanade.presentation.library.components.librarySelectionActions
import eu.kanade.presentation.library.filter.HiddenTitleActions
import eu.kanade.presentation.library.movedToProfileMessage
import eu.kanade.presentation.library.settings.LibraryCoverLayoutSettings
import eu.kanade.presentation.library.settings.LibrarySettingsDialog
import eu.kanade.presentation.library.update.rememberReportingLibraryUpdateStarter
import eu.kanade.presentation.more.onboarding.GETTING_STARTED_URL
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoresScreen
import eu.kanade.presentation.more.settings.screen.data.RestoreStatusNotice
import eu.kanade.presentation.more.settings.screen.data.rememberRestoreBackupLauncher
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.category.CategoryEditReturnEffect
import eu.kanade.tachiyomi.ui.category.CategoryScreen
import eu.kanade.tachiyomi.ui.deeplink.searchScreen
import eu.kanade.tachiyomi.ui.entry.EntryScreen
import eu.kanade.tachiyomi.ui.entry.entrySelectionActionLabels
import eu.kanade.tachiyomi.ui.entry.merge.MergeWithSheets
import eu.kanade.tachiyomi.ui.entry.open.rememberEntryOpenMessages
import eu.kanade.tachiyomi.ui.entry.open.rememberEntryOpener
import eu.kanade.tachiyomi.ui.home.LocalHomeContentReadiness
import eu.kanade.tachiyomi.ui.home.navigation.rememberBarSyncAction
import eu.kanade.tachiyomi.ui.library.update.report.LibraryUpdateReportScreen
import eu.kanade.tachiyomi.ui.main.destination.openBrowse
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import androidx.compose.runtime.collectAsState as collectFlowAsState

data object LibraryTab : Tab {

    override val options: TabOptions
        @Composable
        get() = TabOptions(
            index = 0u,
            title = stringResource(MR.strings.label_library),
        )

    override suspend fun onReselect(navigator: Navigator) {
        reselectEvent.send(Unit)
    }

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val opener = rememberEntryOpener()
        val context = currentPlatformContext()
        val scope = rememberCoroutineScope()
        val openMessages = rememberEntryOpenMessages()
        val haptic = LocalHapticFeedback.current
        val graph = LocalAppUiGraph.current
        val profileManager = remember { graph.profileManager }
        val profileUnlock = remember { graph.profileUnlock }
        val updateQueue = remember { graph.libraryUpdateQueue }
        val canDeleteEntries = remember { graph.entryDestructiveRemovalFeature.isOffered }
        val activeProfile by profileManager.activeProfile.collectFlowAsState()
        val visibleProfiles by profileManager.visibleProfiles.collectFlowAsState()

        val viewModel = metroViewModel<LibraryViewModel>()
        val settingsViewModel = metroViewModel<LibrarySettingsViewModel>(key = activeProfile?.id?.toString())
        val state by viewModel.state.collectAsStateWithLifecycle()
        val updateState by viewModel.updateState.collectAsStateWithLifecycle()
        LifecycleStartEffect(viewModel) {
            viewModel.onLibraryShown()
            onStopOrDispose {}
        }
        CategoryEditReturnEffect(viewModel.categoryEditReturn)

        val snackbarHostState = viewModel.snackbarHostState
        val scrollToTopTarget = remember { LibraryScrollToTopTarget() }
        var showMissingExtensions by rememberSaveable { mutableStateOf(false) }

        // A started update also reports its progress on the library's progress strip.
        val updateStarter = rememberReportingLibraryUpdateStarter(
            snackbarHostState,
            updateQueue,
            onViewReport = { navigator.push(LibraryUpdateReportScreen()) },
        )

        val onClickRefresh: suspend (LibraryViewModel.State) -> Boolean = { state ->
            val activePage = state.activePage
            updateStarter.start {
                updateQueue.startNow(
                    category = activePage?.category,
                    sourceId = activePage?.sourceId,
                    entryType = activePage?.entryType,
                )
            }
        }

        val onClickGlobalUpdate: suspend () -> Boolean = {
            updateStarter.start { updateQueue.startNow() }
        }

        val actionLabels = state.selectedEntryTypes.entrySelectionActionLabels()
        val pinAction = state.selectionPinAction
        val selectionActions = librarySelectionActions(
            onDetailsClicked = state.selectedLibraryItems.singleOrNull()?.takeIf(LibraryItem::isSingleTitle)?.let {
                {
                    viewModel.clearSelection()
                    navigator.push(EntryScreen(it.entry.id))
                }
            },
            onPinClicked = viewModel::setSelectionPinned
                .takeUnless { pinAction == LibraryPinSelectionAction.Hidden },
            pinSelection = pinAction == LibraryPinSelectionAction.Pin,
            onMergeClicked = if (state.selection.size == 1) viewModel::startMergeWith else viewModel::openMergeDialog,
            mergesOneTitle = state.selection.size == 1,
            onChangeCategoryClicked = viewModel::openChangeCategoryDialog,
            onMarkAsReadClicked = { viewModel.markReadSelection(true) }
                .takeIf { viewModel.canSetConsumedSelection() },
            onMarkAsUnreadClicked = { viewModel.markReadSelection(false) }
                .takeIf { viewModel.canSetConsumedSelection() },
            markAsReadLabel = actionLabels.markAsReadLabel,
            markAsUnreadLabel = actionLabels.markAsUnreadLabel,
            downloadPresentation = state.selectedEntryTypes.selectionEntryTypePresentation(),
            bookmarkedDownloadsSupported = viewModel.canDownloadSelection(
                DownloadAction.BOOKMARKED_CHAPTERS,
            ),
            onDownloadClicked = viewModel::performDownloadAction
                .takeIf { viewModel.canDownloadSelection() },
            onDeleteDownloadsClicked = viewModel::openDeleteDownloadsDialog
                .takeIf { state.selectedLibraryItems.any { it.downloadCount > 0 } },
            onRemoveClicked = viewModel::openRemovalDialog.takeIf { canDeleteEntries },
            onMigrateClicked = {
                val selection = viewModel.selectedMigrationSubjects()
                viewModel.clearSelection()
                navigator.push(MigrationConfigScreen(selection))
            }.takeIf { viewModel.canMigrateSelection() },
            onMoveToProfileClicked = viewModel::openMoveProfileDialog.takeIf {
                viewModel.isProfileMoveOffered && visibleProfiles.any { it.id != activeProfile?.id }
            },
            onCheckForUpdatesClicked = {
                val entryIds = viewModel.takeSelectionForUpdate()
                scope.launch { val _ = updateStarter.start { updateQueue.startSelection(entryIds) } }
                Unit
            }.takeIf { updateQueue.isOffered },
            onUpdatesClicked = viewModel::openUpdatesDialog,
        )

        val displayMode by viewModel.getDisplayMode()
        val sizing = rememberCoverSizing(viewModel.coverSize, settingsViewModel.libraryPreferences.coverSize::set)
        val displayAction = rememberCoverLayoutAction(displayMode) {
            LibraryCoverLayoutSettings(viewModel = settingsViewModel, sizing = sizing)
        }
        Scaffold(
            frame = ScreenFrame.Covers,
            topBar = {
                val title = state.getToolbarTitle(
                    defaultCategoryTitle = stringResource(MR.strings.default_category_name),
                    page = state.coercedActivePageIndex,
                )
                LibraryToolbar(
                    hasActiveFilters = state.libraryData.filtering.isActive,
                    selectedCount = state.selection.size,
                    title = title,
                    currentGrouping = state.grouping,
                    onClickUnselectAll = viewModel::clearSelection,
                    onClickSelectAll = viewModel::selectAll,
                    onClickInvertSelection = viewModel::invertSelection,
                    onClickFilter = viewModel::showSettingsDialog,
                    displayAction = displayAction,
                    onClickRefresh = {
                        scope.launch { val _ = onClickRefresh(state) }
                        Unit
                    }.takeIf { updateQueue.isOffered },
                    onClickGlobalUpdate = {
                        scope.launch { val _ = onClickGlobalUpdate() }
                        Unit
                    }.takeIf { updateQueue.isOffered },
                    onClickOpenRandomEntry = {
                        scope.launch {
                            val randomItem = viewModel.getRandomLibraryItemForCurrentPage()
                            if (randomItem != null) {
                                opener.open(randomItem.entry)
                            } else {
                                snackbarHostState.showSnackbar(
                                    context.stringResource(MR.strings.no_results_found),
                                )
                            }
                        }
                    },
                    syncAction = rememberBarSyncAction(HomeScreenTabs.Library, navigator),
                    searchQuery = state.searchQuery,
                    onSearchQueryChange = viewModel::search,
                )
            },
            bottomBar = {
                LibraryBottomActionMenu(visible = state.selectionMode, actions = selectionActions)
            },
            snackbarHostState = snackbarHostState,
        ) { contentPadding ->
            val onShowSources = { navigator.openBrowse(BrowseTab.Page.SourceFilters) }
            when {
                state.isLoading -> {
                    LoadingScreen(Modifier.padding(contentPadding))
                }
                state.searchQuery.isNullOrEmpty() && state.isLibraryEmpty -> {
                    val handler = LocalUriHandler.current
                    val restoreBackup = rememberRestoreBackupLauncher()
                    // A restore into an empty library shows here until its first entry arrives
                    FramedContent(modifier = Modifier.padding(contentPadding)) {
                        Column {
                            RestoreStatusNotice(
                                dismissible = true,
                                modifier = Modifier.padding(vertical = KatariTheme.spacing.s),
                            )
                            val hiddenBySources = state.libraryData.filtering.hiddenBySources
                            if (hiddenBySources > 0) {
                                HiddenBySourcesScreen(
                                    count = hiddenBySources,
                                    onShowSources = onShowSources,
                                    modifier = Modifier.weight(1f),
                                    message = pluralStringResource(
                                        MR.plurals.titles_are_hidden,
                                        hiddenBySources,
                                        hiddenBySources,
                                    ),
                                )
                            } else if (rememberSyncStatus()?.libraryIsComing == true) {
                                LibraryComingScreen(
                                    preferences = graph.syncPreferences,
                                    onOpenSync = { navigator.push(SyncScreen()) },
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                EmptyLibraryScreen(
                                    onBrowseSources = { navigator.openBrowse(BrowseTab.Page.Sources) },
                                    onRestoreBackup = restoreBackup,
                                    onOpenGuide = { handler.openUri(GETTING_STARTED_URL) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                else -> SelectableItems(
                    selection = ItemSelection(
                        active = state.selectionMode,
                        onSelectAll = viewModel::selectAll,
                        onClear = viewModel::clearSelection,
                    ),
                    actions = selectionActions,
                ) {
                    val searchesOnlySource = remember(state.displayedPagesSearchQuery) {
                        namesOnlySource(state.displayedPagesSearchQuery.orEmpty())
                    }
                    LibraryContent(
                        pages = state.displayedPages,
                        // Pages are built for the applied query, which trails typing; render what they match.
                        searchQuery = state.displayedPagesSearchQuery,
                        showSearchTips = state.searchQuery == "",
                        selection = state.selection,
                        contentPadding = contentPadding,
                        currentPage = state.coercedActivePageIndex,
                        filtering = state.displayedFiltering,
                        hiddenTitleActions = remember(viewModel) {
                            HiddenTitleActions(
                                onClearFilters = viewModel::clearFilters,
                                onTurnOffDownloadedOnly = viewModel::turnOffDownloadedOnly,
                                onShowSources = onShowSources,
                            )
                        },
                        showPageTabs = state.showCategoryTabs,
                        showItemCounts = state.showEntryCount,
                        onChangeCurrentPage = { index ->
                            state.libraryData.profileId?.let { profileId ->
                                viewModel.onPageSettled(profileId, index)
                            }
                        },
                        onClickItem = { item ->
                            opener.open(item.entry)
                        },
                        onContinueReadingClicked = { item: LibraryItem ->
                            scope.launch {
                                val result = viewModel.continueEntry(context, item.entry)
                                openMessages.report(item.entry.type, result)
                            }
                            Unit
                        }.takeIf { state.showContinueButton },
                        isContinueReadingAvailable = { item ->
                            viewModel.canContinue(item.entry.type)
                        },
                        onToggleSelection = viewModel::toggleSelection,
                        onToggleRangeSelection = { page, item ->
                            viewModel.toggleRangeSelection(page, item)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onRefresh = suspend { onClickRefresh(state) }.takeIf { updateQueue.isOffered },
                        updateState = updateState,
                        onCancelUpdate = viewModel::cancelUpdate,
                        notice = {
                            RestoreStatusNotice(
                                dismissible = true,
                                modifier = Modifier.padding(vertical = KatariTheme.spacing.s),
                            )
                            MissingExtensionsLibraryNotice(
                                onReview = { showMissingExtensions = true },
                                modifier = Modifier.padding(vertical = KatariTheme.spacing.s),
                            )
                            AskedUninstallsNotice(modifier = Modifier.padding(vertical = KatariTheme.spacing.s))
                            OtherDeviceExtensionsLibraryNotice(
                                onReview = { showMissingExtensions = true },
                                modifier = Modifier.padding(vertical = KatariTheme.spacing.s),
                            )
                        },
                        onGlobalSearchClicked = {
                            navigator.push(searchScreen(viewModel.state.value.searchQuery ?: ""))
                        }.takeUnless { searchesOnlySource },
                        getDisplayMode = { viewModel.getDisplayMode() },
                        sizing = sizing,
                        getItemsForPage = { state.getItemsForPage(it) },
                        displaySettingsForPage = state::displaySettingsForPage,
                        scrollToTopTarget = scrollToTopTarget,
                        onSearchQueryChange = viewModel::search,
                    )
                }
            }
        }

        if (showMissingExtensions) {
            MissingExtensionsSheet(
                onDismissRequest = { showMissingExtensions = false },
                onOpenStores = {
                    showMissingExtensions = false
                    navigator.push(ExtensionStoresScreen())
                },
            )
        }

        MergeWithSheets(viewModel.mergeWith, snackbarHostState)
        val onDismissRequest = viewModel::closeDialog
        when (val dialog = state.dialog) {
            is LibraryViewModel.Dialog.SettingsSheet -> run {
                LibrarySettingsDialog(
                    onDismissRequest = onDismissRequest,
                    viewModel = settingsViewModel,
                    category = state.activeSortCategory,
                    filterAvailability = state.libraryData.filtering.availability,
                    sizing = sizing,
                )
            }
            is LibraryViewModel.Dialog.ChangeCategory -> {
                ChangeCategoryDialog(
                    initialSelection = dialog.initialSelection,
                    added = dialog.added,
                    onDismissRequest = onDismissRequest,
                    onEditCategories = { picked ->
                        viewModel.leaveToEditCategories(dialog.items, picked)
                        navigator.push(CategoryScreen())
                    },
                    onConfirm = { include, exclude ->
                        viewModel.clearSelection()
                        viewModel.setEntryCategories(dialog.items, include, exclude)
                    },
                )
            }
            is LibraryViewModel.Dialog.Remove -> {
                LibraryRemovalDialog(
                    removal = dialog.removal,
                    onDismissRequest = onDismissRequest,
                    onConfirm = { removeDownloads ->
                        viewModel.removeEntries(dialog.removal, removeDownloads)
                        viewModel.clearSelection()
                    },
                )
            }
            is LibraryViewModel.Dialog.DeleteDownloads -> {
                DeleteLibraryDownloadsDialog(
                    deletion = dialog.deletion,
                    onDismissRequest = onDismissRequest,
                    onConfirm = {
                        viewModel.deleteDownloads(dialog.deletion)
                        viewModel.clearSelection()
                    },
                )
            }
            is LibraryViewModel.Dialog.MergeRefused -> {
                MergeRefusedDialog(
                    dialog = dialog,
                    onDismissRequest = onDismissRequest,
                    onDeselect = viewModel::deselectMergeRefused,
                )
            }
            is LibraryViewModel.Dialog.MergeEntry -> {
                MergeEditorSheet(
                    title = stringResource(MR.strings.action_merge),
                    confirmLabel = stringResource(MR.strings.action_merge),
                    edit = dialog.edit,
                    onEditChange = viewModel::updateMergeEdit,
                    onConfirm = viewModel::confirmMergeSelection,
                    onDismissRequest = onDismissRequest,
                )
            }
            is LibraryViewModel.Dialog.Updates -> {
                LibraryUpdatesSheet(
                    entries = dialog.entries,
                    updateMode = dialog.updateMode,
                    newChapters = dialog.newChapters,
                    downloadSetNote = dialog.downloadSetNote,
                    chapterWork = viewModel::chapterWork,
                    newChapterSetups = viewModel.newChapterSetups,
                    onSetUpWork = viewModel::setUpNewChapterWork,
                    onUpdateModeSelected = viewModel::setUpdateMode,
                    onNewChapterModeSelected = viewModel::setNewChapterMode,
                    onDismissRequest = viewModel::closeUpdatesDialog,
                )
            }
            is LibraryViewModel.Dialog.MoveProfile -> {
                MoveEntriesProfileDialog(
                    profiles = dialog.profiles,
                    onDismissRequest = onDismissRequest,
                    onProfileSelected = { profile ->
                        scope.launch {
                            val authenticated = if (profileManager.profileRequiresAuthNow(profile.id)) {
                                profileUnlock.unlockToMoveEntries(context, profile.name)
                            } else {
                                true
                            }
                            if (authenticated) {
                                viewModel.openMoveCategoryDialog(profile)
                            }
                        }
                    },
                )
            }
            is LibraryViewModel.Dialog.MoveCategory -> {
                MoveEntriesCategoryDialog(
                    categories = dialog.categories,
                    onDismissRequest = onDismissRequest,
                    onCategorySelected = { categoryId ->
                        viewModel.prepareMoveToProfile(dialog.profile, categoryId)
                    },
                )
            }
            is LibraryViewModel.Dialog.MoveConflict -> {
                val conflict = dialog.preview.questions[dialog.conflictIndex]
                MoveEntriesConflictDialog(
                    conflict = conflict,
                    conflictNumber = dialog.conflictIndex + 1,
                    conflictCount = dialog.preview.questions.size,
                    sourceProfileName = activeProfile?.name.orEmpty(),
                    destinationProfileName = dialog.profile.name,
                    sourceName = viewModel.getSourceDisplayName(conflict.sourceEntry.source),
                    onDismissRequest = onDismissRequest,
                    onResolve = viewModel::resolveMoveConflict,
                )
            }
            null -> {}
        }

        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = state.selectionMode,
            onBackCompleted = viewModel::clearSelection,
        )

        HideDocksForSelection(selecting = state.selectionMode, onEndSelection = viewModel::clearSelection)

        val contentReadiness = LocalHomeContentReadiness.current
        LaunchedEffect(state.isLoading) {
            if (!state.isLoading) {
                contentReadiness.onContentReady()
            }
        }

        LaunchedEffect(Unit) {
            launch { queryEvent.receiveAsFlow().collect(viewModel::search) }
            launch {
                // Reselecting the tab first returns the page to its top; only a page already there opens the sheet.
                reselectEvent.receiveAsFlow().collectLatest {
                    if (!scrollToTopTarget.scrollToTop()) viewModel.showSettingsDialog()
                }
            }
            launch {
                viewModel.moveEvents.receiveAsFlow().collect { event ->
                    when (event) {
                        is LibraryViewModel.MoveEvent.Success -> {
                            val message = context.movedToProfileMessage(event.result, event.profile) ?: return@collect
                            val open = snackbarHostState.showSnackbar(
                                message,
                                actionLabel = context.stringResource(MR.strings.action_open),
                                duration = SnackbarDuration.Long,
                            )
                            if (open) {
                                val _ = switchToProfile(
                                    context = context,
                                    profileManager = profileManager,
                                    profileUnlock = profileUnlock,
                                    lock = graph.activeProfileLock,
                                    profile = event.profile,
                                )
                            }
                        }
                        LibraryViewModel.MoveEvent.Error ->
                            snackbarHostState.showSnackbar(
                                context.stringResource(MR.strings.move_entries_failed),
                                duration = SnackbarDuration.Long,
                            )
                    }
                }
            }
            launch {
                viewModel.mergeLapsedEvents.receiveAsFlow().collect {
                    snackbarHostState.showSnackbar(
                        context.stringResource(MR.strings.merge_not_saved_changed),
                        duration = SnackbarDuration.Long,
                    )
                }
            }
            launch {
                viewModel.removalEvents.receiveAsFlow().collect { event ->
                    when (event) {
                        is LibraryViewModel.RemovalEvent.LockedInMerge -> snackbarHostState.showSnackbar(
                            context.stringResource(
                                MR.strings.merge_locked_member_removal,
                                event.memberTitle,
                                event.mergedEntryTitle,
                            ),
                            duration = SnackbarDuration.Long,
                        )
                    }
                }
            }
        }
    }

    // For invoking search from other screen
    private val queryEvent = Channel<String>()
    suspend fun search(query: String) = queryEvent.send(query)

    // Tab reselection, handled by the visible page
    private val reselectEvent = Channel<Unit>()
}
