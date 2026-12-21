package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.AccountCircle
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.content.LogoSize
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.EmptyScreenAction
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.feedback.ProblemContent
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.feedback.SnackbarResult
import app.katari.presentation.kit.sheet.PopoverAnchor
import app.katari.presentation.kit.surface.Pill
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.stableStatusBars
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.presentation.browse.immersive.rememberEntryImmersivePositionState
import eu.kanade.tachiyomi.ui.browse.feed.timeline.FeedRow
import eu.kanade.tachiyomi.ui.browse.feed.timeline.feedRows
import eu.kanade.tachiyomi.ui.browse.feed.timeline.newRowCount
import eu.kanade.tachiyomi.ui.browse.immersive.EntryImmersiveContent
import eu.kanade.tachiyomi.ui.browse.immersive.EntryImmersiveItem
import eu.kanade.tachiyomi.ui.browse.immersive.EntryImmersiveItemKey
import eu.kanade.tachiyomi.ui.browse.immersive.EntryImmersiveViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.source.model.CatalogListItem
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun EntryImmersiveFeedContent(
    timelineModel: FeedViewModel<FeedListItem>,
    immersiveModel: EntryImmersiveViewModel,
    snackbarHostState: SnackbarHostState,
    activeSource: Source,
    feedLabel: FeedLabel,
    onShowFeedPicker: () -> Unit,
    feedPickerAnchor: PopoverAnchor,
    onExitImmersive: () -> Unit,
    onEntryClick: (Entry) -> Unit,
    onLibraryAction: (Entry) -> Unit,
    libraryMenu: @Composable (Entry) -> Unit,
    onWebViewClick: (() -> Unit)?,
    onPagingBlockedChange: (Boolean) -> Unit,
    jumpToNewestRequest: Int,
    modifier: Modifier = Modifier,
) {
    val timelineState by timelineModel.state.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val retryLabel = stringResource(MR.strings.action_retry)
    val signInLabel = stringResource(MR.strings.action_sign_in)
    val errors = rememberFeedErrorPresentation(activeSource.id, onSignedIn = timelineModel::retryFailed)

    LaunchedEffect(timelineState.error) {
        val error = timelineState.error ?: return@LaunchedEffect
        if (timelineState.itemRefs.isEmpty() || error.hasOwnNotice()) return@LaunchedEffect
        val signIn = errors.signIn(error)
        val result = snackbarHostState.showSnackbar(
            message = errors.message(error),
            actionLabel = if (signIn != null) signInLabel else retryLabel,
            duration = SnackbarDuration.Indefinite,
        )
        if (result == SnackbarResult.ActionPerformed) signIn?.invoke() ?: timelineModel.refresh()
    }

    if (!timelineState.stateLoaded ||
        (!timelineState.hasLoaded && timelineState.isRefreshing && timelineState.itemRefs.isEmpty())
    ) {
        LoadingScreen(modifier)
        return
    }

    if (timelineState.itemRefs.isEmpty()) {
        val retry =
            EmptyScreenAction(MR.strings.action_retry, MaterialSymbols.Rounded.Refresh) { timelineModel.refresh() }
        val failure = timelineState.error
        if (failure != null) {
            ProblemContent(
                message = errors.message(failure),
                actions = listOfNotNull(
                    errors.signIn(failure)?.let {
                        ProblemAction(signInLabel, it, MaterialSymbols.Rounded.AccountCircle)
                    },
                    ProblemAction(stringResource(retry.stringRes), retry.onClick, retry.icon),
                ),
                modifier = modifier,
            )
        } else {
            EmptyScreen(
                stringRes = MR.strings.no_results_found,
                modifier = modifier,
                reason = EmptyReason.NoMatch,
                actions = persistentListOf(retry),
            )
        }
        return
    }

    // Every row but the divider is a page; the first seen entry carries the marker instead.
    val pages = remember(timelineState.itemRefs, timelineState.gaps, timelineState.newItems) {
        feedRows(timelineState.itemRefs, timelineState.gaps, timelineState.newItems)
            .filterNot { it is FeedRow.SeenDivider }
    }
    val firstSeenPage = pages.indexOfFirst { it is FeedRow.Item && it.ref == timelineState.newItems?.firstSeen }
        .takeIf { it > 0 && pages[it - 1] !is FeedRow.Gap }
    val initialSavedItem = remember(timelineModel) { timelineModel.savedAnchorSnapshot().resolvedItem() }
    val initialPage = pages.indexOfFirst { it is FeedRow.Item && it.ref == initialSavedItem }.coerceAtLeast(0)
    val positionState = rememberEntryImmersivePositionState(
        resetKey = timelineModel,
        initialItemIndex = initialPage,
    )

    EntryImmersiveContent(
        // A last page past the items loads older ones, says why they failed or that the feed ends
        itemCount = { pages.size + 1 },
        itemIdentity = { page -> pages.itemRef(page)?.toImmersiveItemKey() },
        itemContent = { page ->
            pages.itemRef(page)?.let { rememberFeedImmersiveItem(it, timelineModel) }
        },
        immersiveModel = immersiveModel,
        contextLabel = feedLabel.title,
        contextSupportingLabel = feedLabel.subtitle,
        contextLeadingContent = {
            LocalAppUiGraph.current.sourceRows.Icon(source = activeSource, size = LogoSize.Inline, modifier = Modifier)
        },
        onContextClick = onShowFeedPicker,
        contextAnchor = feedPickerAnchor,
        onExitImmersive = onExitImmersive,
        onEntryClick = onEntryClick,
        onLibraryAction = onLibraryAction,
        libraryMenu = libraryMenu,
        onPagingBlockedChange = onPagingBlockedChange,
        positionState = positionState,
        refreshing = timelineState.isRefreshing,
        onRefresh = { timelineModel.refresh() },
        pageRequest = jumpToNewestRequest,
        onPageSettled = { page ->
            pages.itemRef(page)?.let { timelineModel.saveAnchor(it, scrollOffset = 0) }
        },
        onNearEnd = { timelineModel.loadMore() },
        nonEntryPage = { page, pagerState ->
            if (page == pages.size) {
                {
                    FeedEndPage(
                        state = timelineState,
                        feedName = feedLabel.line,
                        errors = errors,
                        onRetry = timelineModel::loadMore,
                        onWebViewClick = onWebViewClick,
                        onMoveToTop = { coroutineScope.launch { pagerState.animateScrollToPage(0) } },
                        onRefresh = timelineModel::refresh,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                (pages.getOrNull(page) as? FeedRow.Gap)?.let { row ->
                    {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = KatariTheme.spacing.l),
                            contentAlignment = Alignment.Center,
                        ) {
                            FeedGapRow(
                                status = timelineState.gapStatus(row.gap, errors),
                                onLoad = { timelineModel.loadGap(row.gap) },
                            )
                        }
                    }
                }
            }
        },
        modifier = modifier,
    ) { pagerState ->
        val statusBarTop = WindowInsets.stableStatusBars.asPaddingValues().calculateTopPadding()
        // A position another device moved to
        val positionRequest = timelineState.positionRequest
        LaunchedEffect(pagerState, positionRequest, pages) {
            val request = positionRequest ?: return@LaunchedEffect
            val page = pages.indexOfFirst { it is FeedRow.Item && it.ref == request.item }
            if (page < 0) return@LaunchedEffect
            pagerState.scrollToPage(page)
            timelineModel.positionShown(request)
        }
        KeepFeedPositionAcrossPrepends(
            rows = pages,
            viewportKey = pagerState,
            firstVisibleItem = { isItem -> pagerState.currentPage.takeIf(isItem)?.let { it to 0 } },
            requestScrollToItem = { index, _ -> pagerState.requestScrollToPage(index) },
        )
        // The catching-up note is wider than the pills, so it gets a row of its own below them
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = statusBarTop + KatariTheme.spacing.l),
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (firstSeenPage != null && pagerState.currentPage == firstSeenPage) {
                    Pill(
                        text = stringResource(MR.strings.browse_feed_seen_before),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = KatariTheme.spacing.l),
                    )
                }
                FeedNewItemsIndicator(
                    state = timelineState,
                    viewModel = timelineModel,
                    rowCount = pages.size,
                    newRowCount = pages.newRowCount(timelineState.newItems),
                    viewportKey = pagerState,
                    viewport = {
                        FeedViewport(
                            canScrollBackward = pagerState.canScrollBackward,
                            totalItemsCount = pagerState.pageCount,
                            firstVisibleRow = pagerState.currentPage,
                        )
                    },
                    onScrollToNewest = { coroutineScope.launch { pagerState.scrollToPage(0) } },
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            if (timelineState.catchingUp) FeedCatchingUpNote()
        }
    }
}

// A release shows the chapter a tap on it reads, and keeps its page while that chapter changes as it's read
@Composable
private fun rememberFeedImmersiveItem(
    itemRef: FeedItemRef,
    timelineModel: FeedViewModel<FeedListItem>,
): EntryImmersiveItem? {
    val item by remember(itemRef, timelineModel) { timelineModel.itemState(itemRef) }.collectAsState()
    val feedItem = item ?: return null
    val entry = (feedItem.entry as? CatalogListItem.EntryItem)?.entry ?: return null
    return EntryImmersiveItem(entry, feedItem.chapterToRead(), itemRef.toImmersiveItemKey())
}

private fun List<FeedRow>.itemRef(page: Int): FeedItemRef? {
    return (getOrNull(page) as? FeedRow.Item)?.ref
}

private fun FeedItemRef.toImmersiveItemKey(): EntryImmersiveItemKey {
    return EntryImmersiveItemKey(id = id, type = type, release = key.takeIf { chapterIds.isNotEmpty() })
}
