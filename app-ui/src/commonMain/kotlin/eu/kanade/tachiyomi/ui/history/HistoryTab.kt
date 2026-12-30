package eu.kanade.tachiyomi.ui.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.core.common.HomeScreenTabs
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.navigation.EntryOpenResult
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.sync.client.part.DataGroup
import app.katari.sync.ui.choice.rememberOpenProfileSyncs
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.TabOptions
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.entry.components.EntryChapterSheet
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.history.HistoryScreen
import eu.kanade.presentation.history.components.HistoryClearDialog
import eu.kanade.presentation.history.components.HistoryRemoveDialog
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.entry.EntryScreen
import eu.kanade.tachiyomi.ui.entry.chapters.rememberChapterSourcePage
import eu.kanade.tachiyomi.ui.entry.open.rememberEntryOpenMessages
import eu.kanade.tachiyomi.ui.history.activity.HistoryActivityScreen
import eu.kanade.tachiyomi.ui.home.LocalHomeContentReadiness
import eu.kanade.tachiyomi.ui.home.navigation.rememberBarSyncAction
import eu.kanade.tachiyomi.ui.main.destination.openBrowse
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import tachiyomi.presentation.core.i18n.stringResource

data object HistoryTab : Tab {

    private val snackbarHostState = SnackbarHostState()

    private val resumeLastReadEvent = Channel<Unit>()

    override val options: TabOptions
        @Composable
        get() = TabOptions(
            index = 2u,
            title = stringResource(MR.strings.history),
        )

    override suspend fun onReselect(navigator: Navigator) {
        resumeLastReadEvent.send(Unit)
    }

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = currentPlatformContext()
        val graph = LocalAppUiGraph.current
        val entryTypePresentationFeature = graph.entryTypePresentationFeature
        val contentReadiness = LocalHomeContentReadiness.current
        val scope = rememberCoroutineScope()
        val openMessages = rememberEntryOpenMessages()
        val viewModel = metroViewModel<HistoryViewModel>()
        val state by viewModel.state.collectAsStateWithLifecycle()
        val dayDurations by viewModel.dayDurations.collectAsStateWithLifecycle()

        HistoryScreen(
            state = state,
            dayDurations = dayDurations,
            snackbarHostState = snackbarHostState,
            onSearchQueryChange = viewModel::updateSearchQuery,
            onClickDay = { date ->
                navigator.push(HistoryActivityScreen(startLocalDate = date.toString(), endLocalDate = date.toString()))
            },
            onClickCover = { item ->
                scope.launch {
                    navigator.push(EntryScreen(viewModel.getVisibleEntryId(item.historyItem.entryId)))
                }
            },
            canResume = { item -> viewModel.isOpenApplicable(item.historyItem.entryType) },
            onClickResume = { item ->
                scope.launch {
                    val result = viewModel.openHistory(context, item.historyItem) ?: return@launch
                    openMessages.report(item.historyItem.entryType, result)
                }
            },
            onClickDelete = { item -> viewModel.setDialog(HistoryViewModel.Dialog.Delete(item)) },
            onDialogChange = viewModel::setDialog,
            onShowSources = { navigator.openBrowse(BrowseTab.Page.SourceFilters) },
            syncAction = rememberBarSyncAction(HomeScreenTabs.History, navigator),
            otherReadingDevice = viewModel::otherReadingDevice,
        )

        val openChapterPage = rememberChapterSourcePage(onReturned = viewModel::refreshVisitedEntry)
        val onDismissRequest = { viewModel.setDialog(null) }
        when (val dialog = state.dialog) {
            is HistoryViewModel.Dialog.Delete -> {
                HistoryRemoveDialog(
                    title = dialog.item.visibleTitle,
                    onDismissRequest = onDismissRequest,
                    onRemove = { viewModel.removeFromHistory(dialog.item.historyItem) },
                )
            }
            is HistoryViewModel.Dialog.DeleteAll -> {
                val syncs = rememberOpenProfileSyncs()
                HistoryClearDialog(
                    historySyncs = syncs(DataGroup.HISTORY),
                    statisticsSync = syncs(DataGroup.STATISTICS),
                    onDismissRequest = onDismissRequest,
                    onClear = viewModel::clearHistory,
                )
            }
            is HistoryViewModel.Dialog.LockedChapter -> {
                EntryChapterSheet(
                    entry = dialog.entry,
                    owner = dialog.owner,
                    chapter = dialog.chapter,
                    lockTime = dialog.lockTime,
                    showLanguage = dialog.showLanguage,
                    isSingleTitle = dialog.isSingleTitle,
                    onDismissRequest = onDismissRequest,
                    onOpen = null,
                    onOpenInWebView = openChapterPage?.let { open ->
                        {
                            viewModel.visitSource(dialog.owner)
                            open(dialog.owner, dialog.chapter)
                        }
                    },
                )
            }
            null -> {}
        }

        LaunchedEffect(state.list) {
            if (state.list != null) {
                contentReadiness.onContentReady()
            }
        }

        LaunchedEffect(Unit) {
            viewModel.events.collectLatest { e ->
                when (e) {
                    HistoryViewModel.Event.InternalError ->
                        snackbarHostState.showSnackbar(context.stringResource(MR.strings.internal_error))
                    HistoryViewModel.Event.HistoryCleared ->
                        snackbarHostState.showSnackbar(context.stringResource(MR.strings.clear_history_completed))
                }
            }
        }

        LaunchedEffect(Unit) {
            resumeLastReadEvent.receiveAsFlow().collectLatest {
                val history = viewModel.getMostRecentItem()?.historyItem
                if (history == null) {
                    snackbarHostState.showSnackbar(context.stringResource(MR.strings.no_next_item))
                    return@collectLatest
                }

                when (val result = viewModel.openHistory(context, history)) {
                    null -> {
                        snackbarHostState.showSnackbar(
                            context.stringResource(
                                history.entryType.entryTypePresentation(entryTypePresentationFeature).noNextChildLabel,
                            ),
                        )
                    }
                    EntryOpenResult.Inapplicable -> {
                        snackbarHostState.showSnackbar(context.stringResource(MR.strings.no_next_item))
                    }
                    else -> openMessages.report(history.entryType, result)
                }
            }
        }
    }
}
