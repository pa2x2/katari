package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.catalogue.EntryCatalogueSourceInfo
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.Help
import app.katari.icons.materialsymbols.rounded.OpenInBrowser
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.EmptyScreenAction
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.feedback.ProblemContent
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.layout.CoverSizing
import app.katari.presentation.kit.layout.coverGridCells
import app.katari.presentation.kit.layout.coverListCells
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.presentation.browse.components.BrowseSourceLoadingItem
import eu.kanade.presentation.browse.components.LocalFolderEmpty
import eu.kanade.presentation.browse.components.hasNoTitles
import eu.kanade.presentation.browse.components.localSourceGuideAction
import eu.kanade.presentation.browse.components.rememberLocalFolderContents
import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import eu.kanade.tachiyomi.ui.browse.feed.timeline.FeedRow
import eu.kanade.tachiyomi.ui.browse.feed.timeline.feedRows
import eu.kanade.tachiyomi.ui.browse.feed.timeline.rowCountAbove
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.i18n.platform.stringResource as coreStringResource

@OptIn(FlowPreview::class)
@Composable
fun CatalogFeedBrowseContent(
    source: EntryCatalogueSourceInfo?,
    viewModel: FeedViewModel<FeedListItem>,
    sizing: CoverSizing,
    displayMode: LibraryDisplayMode,
    showsTypeBadge: Boolean,
    snackbarHostState: SnackbarHostState,
    contentPadding: PaddingValues,
    onWebViewClick: (() -> Unit)?,
    onHelpClick: () -> Unit,
    onItemClick: (FeedListItem) -> Unit,
    onItemLongClick: (FeedListItem) -> Unit,
    itemMenu: @Composable (FeedListItem) -> Unit,
) {
    val context = currentPlatformContext()
    val errors = rememberFeedErrorPresentation(source?.id, onFixed = viewModel::retryFailed)
    val state by viewModel.state.collectAsState()
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val rows = remember(state.itemRefs, state.gaps, state.newItems) {
        feedRows(state.itemRefs, state.gaps, state.newItems)
    }
    val arrivalRowCount = rows.rowCountAbove(state.arrivalsWaitAbove)
    // This content leaves composition while immersive mode is shown. Keep this guard
    // composition-local so returning to the regular feed restores its latest anchor.
    var restoredDisplayMode by remember { mutableStateOf<String?>(null) }

    val requiresRepair = state.error?.requiresFilterRepair() == true
    val savedAnchor = viewModel.savedAnchorSnapshot()

    LaunchedEffect(state.error) {
        val error = state.error ?: return@LaunchedEffect
        if (state.itemRefs.isEmpty() || error.hasOwnNotice()) return@LaunchedEffect

        val fix = errors.fixAction(error)
        val picked = snackbarHostState.showSnackbar(
            message = errors.message(error),
            actionLabel = fix?.label ?: context.coreStringResource(MR.strings.action_retry),
            duration = SnackbarDuration.Indefinite,
        )
        if (picked) {
            fix?.onClick?.invoke() ?: viewModel.refresh()
        } else {
            snackbarHostState.dismissCurrent()
        }
    }

    LaunchedEffect(displayMode, rows, savedAnchor) {
        if (rows.isEmpty()) return@LaunchedEffect

        val modeKey = displayMode.serialize()
        if (restoredDisplayMode == modeKey) return@LaunchedEffect

        val anchorItem = savedAnchor.resolvedItem()
        val anchorIndex = rows.indexOfFirst { it is FeedRow.Item && it.ref == anchorItem }.coerceAtLeast(0)

        when (displayMode) {
            LibraryDisplayMode.List -> listState.scrollToItem(anchorIndex, savedAnchor.scrollOffset)
            else -> gridState.scrollToItem(anchorIndex, savedAnchor.scrollOffset)
        }

        restoredDisplayMode = modeKey
    }

    // A position another device moved to, after the restore above has placed the feed.
    LaunchedEffect(displayMode, rows, state.positionRequest, restoredDisplayMode) {
        val request = state.positionRequest ?: return@LaunchedEffect
        if (restoredDisplayMode != displayMode.serialize()) return@LaunchedEffect
        val index = rows.indexOfFirst { it is FeedRow.Item && it.ref == request.item }
        if (index < 0) return@LaunchedEffect
        when (displayMode) {
            LibraryDisplayMode.List -> listState.scrollToItem(index, request.scrollOffset)
            else -> gridState.scrollToItem(index, request.scrollOffset)
        }
        viewModel.positionShown(request)
    }

    LaunchedEffect(displayMode, rows) {
        val firstVisible = when (displayMode) {
            LibraryDisplayMode.List -> snapshotFlow {
                listState.firstVisibleItemIndex to
                    listState.firstVisibleItemScrollOffset
            }
            else -> snapshotFlow { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }
        }
        firstVisible
            .distinctUntilChanged()
            .debounce(ANCHOR_SAVE_DEBOUNCE_MILLIS)
            .collectLatest { (index, offset) ->
                val item = rows.getOrNull(index) as? FeedRow.Item ?: return@collectLatest
                viewModel.saveAnchor(itemRef = item.ref, scrollOffset = offset)
            }
    }

    KeepFeedPositionAcrossPrepends(
        rows = rows,
        arrivalRowCount = arrivalRowCount,
        viewportKey = displayMode,
        firstVisibleItem = { isItem ->
            when (displayMode) {
                LibraryDisplayMode.List -> listState.firstVisibleFeedItem(isItem)
                else -> gridState.firstVisibleFeedItem(isItem)
            }
        },
        requestScrollToItem = { index, scrollOffset ->
            when (displayMode) {
                LibraryDisplayMode.List -> listState.requestScrollToItem(index, scrollOffset)
                else -> gridState.requestScrollToItem(index, scrollOffset)
            }
        },
    )

    LaunchedEffect(
        displayMode,
        state.isRefreshing,
        state.isAppending,
        state.appendError,
        state.nextPageKey,
        rows.size,
    ) {
        val lastVisibleFlow = when (displayMode) {
            LibraryDisplayMode.List -> snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            else -> snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
        }
        lastVisibleFlow
            .distinctUntilChanged()
            .collectLatest { lastVisibleItemIndex ->
                if (shouldLoadMore(lastVisibleItemIndex, rows.size, state)) {
                    viewModel.loadMore()
                }
            }
    }

    if (!state.stateLoaded || (!state.hasLoaded && state.isRefreshing && state.itemRefs.isEmpty())) {
        LoadingScreen(Modifier.padding(contentPadding))
        return
    }

    if (state.itemRefs.isEmpty()) {
        if (source?.id == LOCAL_SOURCE_ID && !requiresRepair) {
            val folder = rememberLocalFolderContents(loading = state.isRefreshing)
            if (folder == null) {
                LoadingScreen(Modifier.padding(contentPadding))
                return
            }
            if (folder.hasNoTitles()) {
                LocalFolderEmpty(Modifier.padding(contentPadding))
                return
            }
        }
        val actions = if (requiresRepair) {
            emptyList()
        } else if (source?.id == LOCAL_SOURCE_ID) {
            listOf(localSourceGuideAction())
        } else {
            listOfNotNull(
                EmptyScreenAction(
                    stringRes = MR.strings.action_retry,
                    icon = MaterialSymbols.Rounded.Refresh,
                    onClick = viewModel::refresh,
                ),
                onWebViewClick?.let {
                    EmptyScreenAction(
                        stringRes = MR.strings.action_open_in_web_view,
                        icon = MaterialSymbols.Rounded.OpenInBrowser,
                        onClick = it,
                    )
                },
                EmptyScreenAction(
                    stringRes = MR.strings.label_help,
                    icon = MaterialSymbols.AutoMirroredRounded.Help,
                    onClick = onHelpClick,
                ),
            )
        }
        val failure = state.error
        if (failure != null) {
            ProblemContent(
                message = errors.message(failure),
                actions = listOfNotNull(errors.fixAction(failure)) +
                    actions.map { ProblemAction(stringResource(it.stringRes), it.onClick, it.icon) },
                modifier = Modifier.padding(contentPadding),
            )
        } else {
            EmptyScreen(
                stringRes = MR.strings.no_results_found,
                modifier = Modifier.padding(contentPadding),
                reason = EmptyReason.NoMatch,
                actions = actions,
            )
        }
        return
    }

    val sourceItemOrientation = source?.itemOrientation ?: EntryItemOrientation.VERTICAL
    val columns = coverGridCells(sizing.size, wideCovers = sourceItemOrientation == EntryItemOrientation.HORIZONTAL)
    val showFooter = state.isAppending || state.appendError != null || state.nextPageKey == null
    val footer: @Composable () -> Unit = {
        val appendError = state.appendError
        when {
            state.isAppending -> BrowseSourceLoadingItem()
            appendError != null -> FeedAppendErrorRow(
                message = errors.message(appendError),
                onRetry = viewModel::loadMore,
                onWebViewClick = onWebViewClick,
                fix = errors.fixAction(appendError),
            )
            else -> FeedEndLine()
        }
    }
    // In lists the boundary rows line up with the edges of the entry cards around them; in grids the content padding
    // already insets them.
    val boundaryModifier = if (displayMode == LibraryDisplayMode.List) {
        Modifier.padding(horizontal = KatariTheme.spacing.m)
    } else {
        Modifier
    }
    val rowContent: @Composable (FeedRow, @Composable (FeedRow.Item) -> Unit) -> Unit = { row, item ->
        when (row) {
            is FeedRow.Item -> item(row)
            is FeedRow.Gap -> FeedGapRow(
                status = state.gapStatus(row.gap, errors),
                onLoad = { viewModel.loadGap(row.gap) },
                modifier = boundaryModifier,
            )
            FeedRow.SeenDivider -> FeedSeenDivider(modifier = boundaryModifier)
        }
    }

    val marks = remember(viewModel, showsTypeBadge) { FeedCoverMarks(showsTypeBadge) }
    val comfortableRowContent: @Composable (FeedRow) -> Unit = { row ->
        rowContent(row) {
            CatalogFeedComfortableGridItem(
                ref = it.ref,
                viewModel = viewModel,
                sourceItemOrientation = sourceItemOrientation,
                marks = marks,
                onItemClick = onItemClick,
                onItemLongClick = onItemLongClick,
                itemMenu = itemMenu,
            )
        }
    }

    val backToTop = rememberFeedBackToTopState(
        viewportHeight = {
            when (displayMode) {
                LibraryDisplayMode.List -> listState.layoutInfo.viewportSize.height
                else -> gridState.layoutInfo.viewportSize.height
            }
        },
    )

    Box(modifier = Modifier.nestedScroll(backToTop)) {
        when (displayMode) {
            LibraryDisplayMode.List -> FeedLazyList(
                rows = rows,
                listState = listState,
                contentPadding = contentPadding,
                showFooter = showFooter,
                rowContent = { row ->
                    rowContent(row) {
                        CatalogFeedListItem(
                            ref = it.ref,
                            viewModel = viewModel,
                            marks = marks,
                            onItemClick = onItemClick,
                            onItemLongClick = onItemLongClick,
                            itemMenu = itemMenu,
                        )
                    }
                },
                footer = footer,
            )
            LibraryDisplayMode.ComfortableGrid -> FeedLazyGrid(
                rows = rows,
                columns = columns,
                sizing = sizing,
                gridState = gridState,
                contentPadding = contentPadding,
                showFooter = showFooter,
                rowContent = comfortableRowContent,
                footer = footer,
            )
            LibraryDisplayMode.ComfortableList -> FeedLazyGrid(
                rows = rows,
                columns = coverListCells(),
                sizing = null,
                gridState = gridState,
                contentPadding = contentPadding,
                showFooter = showFooter,
                rowContent = comfortableRowContent,
                footer = footer,
            )
            LibraryDisplayMode.Shelf -> FeedLazyShelf(
                rows = rows,
                sizing = sizing,
                gridState = gridState,
                contentPadding = contentPadding,
                showFooter = showFooter,
                rowContent = { row ->
                    rowContent(row) {
                        CatalogFeedSpine(
                            ref = it.ref,
                            viewModel = viewModel,
                            marks = marks,
                            onItemClick = onItemClick,
                            onItemLongClick = onItemLongClick,
                            itemMenu = itemMenu,
                        )
                    }
                },
                footer = footer,
            )
            LibraryDisplayMode.CompactGrid, LibraryDisplayMode.CoverOnlyGrid -> FeedLazyGrid(
                rows = rows,
                columns = columns,
                sizing = sizing,
                gridState = gridState,
                contentPadding = contentPadding,
                showFooter = showFooter,
                rowContent = { row ->
                    rowContent(row) {
                        CatalogFeedCompactGridItem(
                            ref = it.ref,
                            viewModel = viewModel,
                            sourceItemOrientation = sourceItemOrientation,
                            showTitle = displayMode == LibraryDisplayMode.CompactGrid,
                            marks = marks,
                            onItemClick = onItemClick,
                            onItemLongClick = onItemLongClick,
                            itemMenu = itemMenu,
                        )
                    }
                },
                footer = footer,
            )
        }

        val scrollToTop: () -> Unit = {
            scope.launch {
                when (displayMode) {
                    LibraryDisplayMode.List -> listState.animateScrollToItem(0)
                    else -> gridState.animateScrollToItem(0)
                }
            }
        }

        // Within the first screen of rows the top is one flick away, so the button would only add noise there.
        val isPastFirstScreen by remember(displayMode, listState, gridState) {
            derivedStateOf {
                when (displayMode) {
                    LibraryDisplayMode.List ->
                        listState.firstVisibleItemIndex >= listState.layoutInfo.visibleItemsInfo.size
                    else -> gridState.firstVisibleItemIndex >= gridState.layoutInfo.visibleItemsInfo.size
                }
            }
        }
        // The note takes the button's place: moving to the top would only fight the move the note announces.
        if (state.catchingUp) {
            FeedCatchingUpNote(
                modifier = Modifier
                    .padding(bottom = contentPadding.calculateBottomPadding() + KatariTheme.spacing.l)
                    .align(androidx.compose.ui.Alignment.BottomCenter),
            )
        } else if (backToTop.isRevealed && isPastFirstScreen) {
            FeedBackToTopButton(
                onClick = {
                    backToTop.hide()
                    scrollToTop()
                },
                modifier = Modifier
                    .padding(
                        end = KatariTheme.spacing.l,
                        bottom = contentPadding.calculateBottomPadding() + KatariTheme.spacing.l,
                    )
                    .align(androidx.compose.ui.Alignment.BottomEnd),
            )
        }

        FeedNewItemsIndicator(
            state = state,
            viewModel = viewModel,
            rowCount = rows.size,
            arrivalRowCount = arrivalRowCount,
            viewportKey = displayMode,
            viewport = {
                when (displayMode) {
                    LibraryDisplayMode.List -> FeedViewport(
                        canScrollBackward = listState.canScrollBackward,
                        totalItemsCount = listState.layoutInfo.totalItemsCount,
                        firstVisibleRow = listState.firstVisibleItemIndex,
                    )
                    else -> FeedViewport(
                        canScrollBackward = gridState.canScrollBackward,
                        totalItemsCount = gridState.layoutInfo.totalItemsCount,
                        firstVisibleRow = gridState.firstVisibleItemIndex,
                    )
                }
            },
            onScrollToNewest = scrollToTop,
            modifier = Modifier
                .padding(top = KatariTheme.spacing.l)
                .align(androidx.compose.ui.Alignment.TopCenter),
        )
    }
}

// A failed append waits for Retry instead of loading again as soon as the end of the feed is visible.
private fun shouldLoadMore(
    lastVisibleItemIndex: Int,
    rowCount: Int,
    state: FeedViewModel.State,
): Boolean {
    if (lastVisibleItemIndex < 0) return false
    if (state.isRefreshing || state.isAppending || state.appendError != null || state.nextPageKey == null) return false

    return lastVisibleItemIndex >= rowCount - 1 - LOAD_MORE_VISIBLE_THRESHOLD
}

private const val ANCHOR_SAVE_DEBOUNCE_MILLIS = 150L
private const val LOAD_MORE_VISIBLE_THRESHOLD = 3
