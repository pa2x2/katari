package eu.kanade.tachiyomi.ui.updates

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.core.common.HomeScreenTabs
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.layout.FramedContent
import app.katari.presentation.kit.navigation.HideDocksForSelection
import app.katari.sync.ui.download.ProvideDownloadElsewhere
import app.katari.ui.di.LocalAppUiGraph
import app.katari.upcoming.UpcomingScreen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.TabOptions
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.entry.chapterwork.ChapterRowWork
import eu.kanade.presentation.entry.components.ChapterDownloadAction
import eu.kanade.presentation.entry.components.EntryChapterSheet
import eu.kanade.presentation.filter.HiddenBySourcesScreen
import eu.kanade.presentation.library.update.rememberLibraryUpdateStarter
import eu.kanade.presentation.updates.UpdatesBottomBarConfig
import eu.kanade.presentation.updates.UpdatesFilterDialog
import eu.kanade.presentation.updates.UpdatesFilterSummaryBar
import eu.kanade.presentation.updates.UpdatesFilteredEmptyScreen
import eu.kanade.presentation.updates.UpdatesLibraryUpdateHeader
import eu.kanade.presentation.updates.UpdatesScreen
import eu.kanade.presentation.updates.UpdatesScreenState
import eu.kanade.presentation.updates.unifiedUpdatesUiItems
import eu.kanade.presentation.updates.updatesDownloadElsewhere
import eu.kanade.presentation.updates.updatesFeedFilterSummary
import eu.kanade.presentation.updates.updatesFeedFooterItem
import eu.kanade.presentation.updates.updatesLibraryUpdateItem
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.entry.EntryScreen
import eu.kanade.tachiyomi.ui.entry.chapters.selected.rememberSelectedChapter
import eu.kanade.tachiyomi.ui.entry.entrySelectionActionLabels
import eu.kanade.tachiyomi.ui.entry.open.rememberEntryOpenMessages
import eu.kanade.tachiyomi.ui.home.LocalHomeContentReadiness
import eu.kanade.tachiyomi.ui.home.navigation.rememberBarSyncAction
import eu.kanade.tachiyomi.ui.library.update.report.LibraryUpdateReportScreen
import eu.kanade.tachiyomi.ui.main.destination.openBrowse
import eu.kanade.tachiyomi.ui.queues.QueuesScreen
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import tachiyomi.domain.updates.model.UpdateItem
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

data object UpdatesTab : Tab {

    override val options: TabOptions
        @Composable
        get() = TabOptions(
            index = 1u,
            title = stringResource(MR.strings.label_recent_updates),
        )

    override suspend fun onReselect(navigator: Navigator) {
        reselectEvent.send(Unit)
    }

    @Composable
    override fun Content() {
        ProvideDownloadElsewhere { UpdatesContent() }
    }

    @Composable
    private fun UpdatesContent() {
        val context = currentPlatformContext()
        val navigator = LocalNavigator.currentOrThrow
        val graph = LocalAppUiGraph.current
        val contentReadiness = LocalHomeContentReadiness.current
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        val openMessages = rememberEntryOpenMessages()
        val viewModel = metroViewModel<UpdatesViewModel>()
        val settingsViewModel = metroViewModel<UpdatesSettingsViewModel>()
        val state by viewModel.state.collectAsStateWithLifecycle()
        val workStatuses by viewModel.workStatuses.collectAsStateWithLifecycle()

        val categories by settingsViewModel.getCategories.subscribe().collectAsState(initial = emptyList())
        val feed = state.feed
        val filterSummary = updatesFeedFilterSummary(feed.filter, categories, feed.sources)

        val libraryUpdateStatus by viewModel.libraryUpdateStatus.collectAsStateWithLifecycle()
        // The last-updated header already shows how the latest update went and opens its report, so no result snackbar.
        val updateStarter = rememberLibraryUpdateStarter(
            viewModel.snackbarHostState,
            onViewRunning = { navigator.push(LibraryUpdateReportScreen()) },
        )

        val onShowSources = { navigator.openBrowse(BrowseTab.Page.SourceFilters) }
        val openUpdateReport = { navigator.push(LibraryUpdateReportScreen()) }
            .takeIf { libraryUpdateStatus.hasReport }
        val selected = state.selected
        val onlySelected = selected.singleOrNull()
        val onlyUpdate = (onlySelected?.update as? UpdateItem.EntryUpdate)?.update
        val selectedChapter = rememberSelectedChapter(
            chapterId = onlyUpdate?.chapterId,
            entryId = onlySelected?.visibleEntryId,
        )
        val isSingleTitle = onlyUpdate?.isSingleTitle == true
        var showsDetails by rememberSaveable { mutableStateOf(false) }
        val openUpdate = { item: UpdatesItem ->
            val _ = scope.launch {
                val result = viewModel.openUpdate(context, item) ?: return@launch
                openMessages.report(item.update.entryType, result)
            }
        }
        val actionLabels = selected.map { it.update.entryType }.entrySelectionActionLabels()

        UpdatesScreen(
            state = UpdatesScreenState<UpdatesItem>(
                isLoading = state.isLoading,
                isEmpty = state.items.isEmpty(),
                selectionMode = state.selectionMode,
                selectedCount = state.selected.size,
                bottomBarConfig = UpdatesBottomBarConfig(
                    visible = state.selected.isNotEmpty(),
                    onBookmarkClicked = {
                        viewModel.bookmarkUpdates(state.selected, true)
                    }.takeIf {
                        viewModel.hasBookmarkAction(selected, bookmark = true)
                    },
                    onRemoveBookmarkClicked = {
                        viewModel.bookmarkUpdates(state.selected, false)
                    }.takeIf {
                        viewModel.hasBookmarkAction(selected, bookmark = false)
                    },
                    onMarkAsReadClicked = {
                        viewModel.markUpdatesConsumed(state.selected, true)
                    }.takeIf {
                        viewModel.hasConsumedAction(selected, consumed = true)
                    },
                    onMarkAsUnreadClicked = {
                        viewModel.markUpdatesConsumed(state.selected, false)
                    }.takeIf {
                        viewModel.hasConsumedAction(selected, consumed = false)
                    },
                    markAsReadLabel = actionLabels.markAsReadLabel,
                    markAsUnreadLabel = actionLabels.markAsUnreadLabel,
                    onDownloadClicked = {
                        viewModel.downloadChapters(state.selected, ChapterDownloadAction.START)
                    }.takeIf {
                        viewModel.canUseDownloadActions(selected) && selected.any {
                            it.update is UpdateItem.EntryUpdate &&
                                it.downloadAvailable &&
                                !it.downloadStateProvider().isOnDevice
                        }
                    },
                    onDeleteClicked = {
                        viewModel.askDeleteDownloads(state.selected)
                    }.takeIf {
                        viewModel.canUseDownloadActions(selected) && selected.any {
                            it.update is UpdateItem.EntryUpdate &&
                                it.downloadStateProvider() == EntryDownloadState.DOWNLOADED
                        }
                    },
                    deletesSeveral = selected.size > 1,
                    downloadElsewhere = updatesDownloadElsewhere(selected),
                    onDownloadElsewhereOpened = { viewModel.toggleAllSelection(false) },
                    selectedChapter = selectedChapter,
                    isSingleTitle = isSingleTitle,
                    onOpenDetails = { showsDetails = true },
                ),
            ),
            snackbarHostState = viewModel.snackbarHostState,
            onSelectAll = viewModel::toggleAllSelection,
            onInvertSelection = viewModel::invertSelection,
            libraryUpdate = libraryUpdateStatus.update,
            onUpdateLibrary = suspend { updateStarter.start(viewModel::updateLibrary) }
                .takeIf { graph.libraryUpdateQueue.isOffered },
            onCalendarClicked = { navigator.push(UpcomingScreen()) },
            onFilterClicked = viewModel::showFilterDialog,
            hasActiveFilters = feed.filter.isActive,
            syncAction = rememberBarSyncAction(HomeScreenTabs.Updates, navigator),
            filterSummary = if (feed.filter.isActive && state.items.isNotEmpty()) {
                {
                    UpdatesFilterSummaryBar(
                        summary = filterSummary,
                        hiddenByFilters = feed.hiddenByFilters,
                        onClick = viewModel::showFilterDialog,
                        onClear = settingsViewModel::clearFilters,
                    )
                }
            } else {
                null
            },
            emptyContent = { modifier ->
                // An update that found nothing still says when it ran and what it couldn't check
                FramedContent(modifier = modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        UpdatesLibraryUpdateHeader(
                            status = libraryUpdateStatus,
                            onClick = openUpdateReport,
                            onCancel = viewModel::cancelLibraryUpdate,
                        )
                        if (feed.hiddenByFilters > 0) {
                            UpdatesFilteredEmptyScreen(
                                summary = filterSummary,
                                onClearFilters = settingsViewModel::clearFilters,
                                modifier = Modifier.weight(1f),
                            )
                        } else if (feed.fromHiddenSources > 0) {
                            HiddenBySourcesScreen(
                                count = feed.fromHiddenSources,
                                onShowSources = onShowSources,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            EmptyScreen(
                                stringRes = MR.strings.information_no_recent,
                                modifier = Modifier.weight(1f),
                                reason = EmptyReason.NothingRecent,
                            )
                        }
                    }
                }
            },
        ) {
            updatesLibraryUpdateItem(
                status = libraryUpdateStatus,
                onClick = openUpdateReport,
                onCancel = viewModel::cancelLibraryUpdate,
            )
            unifiedUpdatesUiItems(
                uiModels = state.getUiModel(),
                selectionMode = state.selectionMode,
                onUpdateSelected = viewModel::toggleSelection,
                onGroupSelected = viewModel::setGroupSelection,
                onToggleGroupExpanded = viewModel::toggleGroupExpanded,
                onClickCover = { item ->
                    navigator.push(EntryScreen(item.visibleEntryId))
                },
                isOpenApplicable = viewModel::isOpenApplicable,
                onClickUpdate = openUpdate,
                onDownloadChapter = viewModel::downloadChapters,
                workOf = { item ->
                    val chapterId = (item.update as? UpdateItem.EntryUpdate)?.update?.chapterId
                    viewModel.chapterWork.applicable(item.update.entryType, item.update.sourceId).map { kind ->
                        val status = chapterId?.let { workStatuses.of(kind.presentation.feature.kind)[it] }
                        ChapterRowWork(kind.presentation, status) { action ->
                            viewModel.runChapterWork(item, kind, action)
                        }
                    }
                },
            )
            updatesFeedFooterItem(
                hiddenByFilters = feed.hiddenByFilters,
                fromHiddenSources = feed.fromHiddenSources,
                onClearFilters = settingsViewModel::clearFilters,
                onShowSources = onShowSources,
            )
        }

        viewModel.chapterWork.Overlays()

        if (showsDetails && selectedChapter != null && onlySelected != null) {
            EntryChapterSheet(
                entry = selectedChapter.entry,
                owner = selectedChapter.owner,
                chapter = selectedChapter.chapter,
                lockTime = selectedChapter.lockTime,
                showLanguage = selectedChapter.showLanguage,
                isSingleTitle = isSingleTitle,
                onDismissRequest = { showsDetails = false },
                onOpen = { openUpdate(onlySelected) }.takeIf { viewModel.isOpenApplicable(onlySelected) },
                // Only a locked chapter opens there, and those aren't updates until they unlock
                onOpenInWebView = null,
            )
        }

        val onDismissDialog = { viewModel.setDialog(null) }
        when (val dialog = state.dialog) {
            is UpdatesViewModel.Dialog.FilterSheet -> {
                UpdatesFilterDialog(
                    onDismissRequest = onDismissDialog,
                    viewModel = settingsViewModel,
                    filter = feed.filter,
                    entryTypes = feed.entryTypes,
                    sources = feed.sources,
                )
            }
            null -> {}
        }

        HideDocksForSelection(selecting = state.selectionMode, onEndSelection = { viewModel.toggleAllSelection(false) })

        LaunchedEffect(state.isLoading) {
            if (!state.isLoading) {
                contentReadiness.onContentReady()
            }
        }
        DisposableEffect(Unit) {
            viewModel.resetNewUpdatesCount()

            onDispose {
                viewModel.resetNewUpdatesCount()
            }
        }
        LaunchedEffect(Unit) {
            reselectEvent.receiveAsFlow().collect { navigator.push(QueuesScreen()) }
        }
    }

    private val reselectEvent = Channel<Unit>()
}
