package eu.kanade.tachiyomi.ui.browse.immersive

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.media.EntryImmersiveMediaSwitches
import app.katari.entry.interactions.media.EntryImmersiveOpenTargetResult
import app.katari.entry.interactions.media.EntryImmersivePlace
import app.katari.entry.interactions.media.EntryImmersivePlaceTracker
import app.katari.entry.interactions.media.EntryImmersivePreloadAheadResult
import app.katari.entry.interactions.media.EntryImmersiveRendererResult
import app.katari.entry.interactions.media.EntryImmersiveUnavailableReason
import app.katari.entry.interactions.media.openOptions
import app.katari.entry.viewer.chrome.ui.loading.ReaderMediaLoadOverlay
import app.katari.entry.viewer.chrome.ui.loading.ReaderMediaLoadState
import app.katari.entry.viewer.chrome.ui.loading.nextTitleSkip
import app.katari.entry.viewer.chrome.ui.pointer.LocalMediaControlHover
import app.katari.entry.viewer.chrome.ui.pointer.mediaControl
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.pager.VerticalPager
import app.katari.presentation.kit.refresh.PullRefresh
import app.katari.presentation.kit.sheet.PopoverAnchor
import app.katari.presentation.kit.shortcut.KeyboardShortcutHandler
import app.katari.presentation.kit.shortcut.ScreenShortcuts
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.background
import app.katari.presentation.kit.window.ReportScreenTitle
import app.katari.presentation.kit.window.WindowFullScreen
import app.katari.presentation.kit.window.stableNavigationBars
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.browse.immersive.EntryImmersivePositionState
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.util.rememberSourceErrorPresentation
import eu.kanade.tachiyomi.ui.entry.open.rememberEntryOpenMessages
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.nameOf
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * [itemCount] is read where it is needed rather than passed as a number: [itemIdentity] may read a live list, such as
 * paging items, and a count captured at the last composition would let the pager ask that list for pages past its end
 * the moment a refresh shrinks it.
 */
@Composable
internal fun EntryImmersiveContent(
    itemCount: () -> Int,
    itemIdentity: (Int) -> EntryImmersiveItemKey?,
    itemContent: @Composable (Int) -> EntryImmersiveItem?,
    immersiveModel: EntryImmersiveViewModel,
    contextLabel: String,
    modifier: Modifier = Modifier,
    contextSupportingLabel: String? = null,
    contextLeadingContent: (@Composable () -> Unit)? = null,
    onContextClick: (() -> Unit)?,
    contextAnchor: PopoverAnchor? = null,
    onExitImmersive: () -> Unit,
    onEntryClick: (Entry) -> Unit,
    onLibraryAction: (Entry) -> Unit,
    onPagingBlockedChange: (Boolean) -> Unit,
    positionState: EntryImmersivePositionState,
    /** A menu [onLibraryAction] may open at the library button, composed there while it shows. */
    libraryMenu: @Composable (Entry) -> Unit = {},
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pageRequest: Int = 0,
    onPageSettled: (Int) -> Unit = {},
    onNearEnd: (Int) -> Unit = {},
    /** Content for a page that holds no entry, or null for entry pages. */
    nonEntryPage: (page: Int, pagerState: PagerState) -> (@Composable () -> Unit)? = { _, _ -> null },
    overlayContent: @Composable BoxScope.(PagerState) -> Unit = {},
) {
    val context = currentPlatformContext()
    val graph = LocalAppUiGraph.current
    val immersiveState by immersiveModel.state.collectAsState()
    val currentItemCount = itemCount()
    val initialPageInBounds = positionState.itemIndex.coerceIn(0, (currentItemCount - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = initialPageInBounds, pageCount = itemCount)
    val scope = rememberCoroutineScope()
    val entryOpenFeature = remember { graph.entryOpenFeature }
    val openMessages = rememberEntryOpenMessages()
    val immersiveFeature = remember { graph.entryImmersiveFeature }
    val currentOnPageSettled by rememberUpdatedState(onPageSettled)
    val currentOnNearEnd by rememberUpdatedState(onNearEnd)
    var pagingBlocked by remember { mutableStateOf(false) }
    val controls = rememberEntryImmersiveControls()

    val preloadAhead = when (
        val result = itemIdentity(pagerState.currentPage)?.type?.let(immersiveFeature::preloadAhead)
    ) {
        is EntryImmersivePreloadAheadResult.Available -> result.titles
        is EntryImmersivePreloadAheadResult.Inapplicable, null -> 0
    }
    // The title before stays open for going back; further back is let go
    val preloadRange = (
        pagerState.currentPage - preloadAhead.coerceAtMost(
            PRELOAD_BEHIND,
        )
        )..(pagerState.currentPage + preloadAhead)
    val retainedItemKeys = buildSet {
        pagerState.settledPage
            .takeIf { it in 0 until currentItemCount }
            ?.let(itemIdentity)
            ?.let(::add)
        for (page in preloadRange) {
            if (page in 0 until currentItemCount) itemIdentity(page)?.let(::add)
        }
    }
    LaunchedEffect(retainedItemKeys) {
        immersiveModel.retain(retainedItemKeys)
    }

    val refreshEnabled = !pagingBlocked && !refreshing
    // The refresh button hides with the controls, so F5 is declared here as well to keep working while they are hidden.
    KeyboardShortcutHandler(ScreenShortcuts.Refresh, enabled = refreshEnabled, onTrigger = onRefresh)

    LaunchedEffect(pageRequest) {
        if (pageRequest > 0 && currentItemCount > 0) pagerState.animateScrollToPage(0)
    }

    LaunchedEffect(currentItemCount) {
        if (currentItemCount > 0 && pagerState.currentPage >= currentItemCount) {
            pagerState.scrollToPage(currentItemCount - 1)
        }
    }

    LaunchedEffect(pagerState, currentItemCount) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collectLatest { page ->
                positionState.updateItemIndex(page)
                currentOnPageSettled(page)
                if (page >= currentItemCount - LOAD_MORE_PAGE_THRESHOLD - 1) currentOnNearEnd(page)
            }
    }

    // The window names the title shown, as the readers and the player name theirs
    ReportScreenTitle(
        pagerState.settledPage.takeIf { it in 0 until currentItemCount }?.let { itemContent(it) }?.entry?.title,
    )

    CompositionLocalProvider(LocalMediaControlHover provides controls.hover.takeIf { controls.followsPointer }) {
        EntryImmersiveFullScreen { fullScreen ->
            PullRefresh(
                refreshing = refreshing,
                enabled = shouldEnableImmersivePullRefresh(pagerState.settledPage, pagingBlocked),
                onRefresh = onRefresh,
                modifier = modifier,
            ) {
                Box(modifier = Modifier.fillMaxSize().immersiveControlsFollowPointer(controls)) {
                    VerticalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(SurfaceContainer.Media),
                        key = { page ->
                            itemIdentity(page)?.let(::entryImmersiveItemKey) ?: "immersive:$page"
                        },
                        userScrollEnabled = !pagingBlocked,
                        beyondViewportPageCount = preloadAhead,
                    ) { page ->
                        nonEntryPage(page, pagerState)?.let { content ->
                            content()
                            return@VerticalPager
                        }

                        val item = itemContent(page)
                        val entry = item?.entry
                        val itemKey = item?.key ?: itemIdentity(page)
                        val itemState = itemKey?.let(immersiveState.items::get)
                        val isActive = page == pagerState.settledPage

                        if (item != null && (page in preloadRange || isActive)) {
                            LaunchedEffect(itemKey) { immersiveModel.load(context, item) }
                        }

                        EntryImmersivePage(
                            entry = entry,
                            itemState = itemState,
                            isActive = isActive,
                            immersiveModel = immersiveModel,
                            contextLabel = contextLabel,
                            contextSupportingLabel = contextSupportingLabel,
                            contextLeadingContent = contextLeadingContent,
                            controls = controls,
                            onNextTitle = if (page < currentItemCount - 1) {
                                { pagerState.stepTitle(scope, 1) }
                            } else {
                                null
                            },
                            titleSteps = if (controls.followsPointer) {
                                ImmersiveTitleSteps(
                                    hasPrevious = page > 0,
                                    hasNext = page < currentItemCount - 1,
                                    onPrevious = { pagerState.stepTitle(scope, -1) },
                                    onNext = { pagerState.stepTitle(scope, 1) },
                                )
                            } else {
                                null
                            },
                            onContextClick = onContextClick,
                            contextAnchor = contextAnchor,
                            onExitImmersive = onExitImmersive,
                            onEntryClick = onEntryClick,
                            onLibraryAction = onLibraryAction,
                            libraryMenu = libraryMenu,
                            showBackToTop = pagerState.currentPage > 0,
                            onBackToTop = { scope.launch { pagerState.animateScrollToPage(0) } },
                            onRefresh = onRefresh,
                            refreshEnabled = refreshEnabled,
                            onOpenChapter = if (entry != null && itemState is EntryImmersiveViewModel.ItemState.Ready) {
                                val openTarget = immersiveFeature.openTarget(itemState.handle)
                                val chapter = itemState.chapter
                                if (openTarget is EntryImmersiveOpenTargetResult.Available &&
                                    chapter?.id == openTarget.childId
                                ) {
                                    { place ->
                                        val result = entryOpenFeature.open(
                                            context = context,
                                            entry = entry,
                                            chapter = chapter,
                                            options = place.openOptions(),
                                        )
                                        openMessages.report(entry.type, result)
                                    }
                                } else {
                                    null
                                }
                            } else {
                                null
                            },
                            onPagingBlockedChange = { blocked ->
                                pagingBlocked = blocked
                                onPagingBlockedChange(blocked)
                            },
                            onRetry = { item?.let { immersiveModel.retry(context, it) } },
                            fullScreen = fullScreen,
                        )
                    }

                    overlayContent(pagerState)
                }
            }
            EntryImmersivePageKeys(pagerState = pagerState, enabled = !pagingBlocked)
        }
    }
}

internal fun shouldEnableImmersivePullRefresh(settledPage: Int, pagingBlocked: Boolean): Boolean {
    return settledPage == 0 && !pagingBlocked
}

@Composable
private fun EntryImmersivePage(
    entry: Entry?,
    itemState: EntryImmersiveViewModel.ItemState?,
    isActive: Boolean,
    immersiveModel: EntryImmersiveViewModel,
    contextLabel: String,
    contextSupportingLabel: String?,
    contextLeadingContent: (@Composable () -> Unit)?,
    controls: EntryImmersiveControls,
    onNextTitle: (() -> Unit)?,
    titleSteps: ImmersiveTitleSteps?,
    onContextClick: (() -> Unit)?,
    contextAnchor: PopoverAnchor?,
    onExitImmersive: () -> Unit,
    onEntryClick: (Entry) -> Unit,
    onLibraryAction: (Entry) -> Unit,
    libraryMenu: @Composable (Entry) -> Unit,
    showBackToTop: Boolean,
    onBackToTop: () -> Unit,
    onRefresh: () -> Unit,
    refreshEnabled: Boolean,
    /** Opens the episode or chapter at the place the feed shows it. */
    onOpenChapter: ((EntryImmersivePlace?) -> Unit)?,
    onPagingBlockedChange: (Boolean) -> Unit,
    onRetry: () -> Unit,
    fullScreen: WindowFullScreen?,
) {
    var bottomOverlayHeightPx by remember { mutableIntStateOf(0) }
    val place = remember(itemState) { EntryImmersivePlaceTracker() }
    val switches = remember(itemState) { EntryImmersiveMediaSwitches() }
    var mediaWidth by remember(itemState) { mutableStateOf<Dp?>(null) }
    // Once the media has shown, a page of it loading later doesn't bring the title's cover back
    var mediaShown by remember(itemState) { mutableStateOf(false) }
    LaunchedEffect(mediaWidth) { if (mediaWidth != null) mediaShown = true }
    val chapterName = (itemState as? EntryImmersiveViewModel.ItemState.Ready)?.chapter?.let { entry?.nameOf(it) }
    val noChapters = (itemState as? EntryImmersiveViewModel.ItemState.Unavailable)?.reason ==
        EntryImmersiveUnavailableReason.NoReadingChild
    val nextTitleSkip = nextTitleSkip(onNextTitle)
    val errors = rememberSourceErrorPresentation(entry?.source, onSignedIn = onRetry)
    val density = LocalDensity.current
    // Where the title and actions sit beside the media, the media's own controls keep clear of the navigation bar
    // instead: a drag along the window's bottom edge is the system's gesture
    val controlsBottomInset = maxOf(
        with(density) { bottomOverlayHeightPx.toDp() },
        WindowInsets.stableNavigationBars.asPaddingValues().calculateBottomPadding(),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            // The pages beside the shown one are composed too, controls and all: Tab moving into them would scroll
            // the pager to an entry the viewer didn't pick.
            .focusProperties { onEnter = { if (!isActive) cancelFocusChange() } }
            .focusGroup()
            .background(SurfaceContainer.Media),
    ) {
        if (entry != null && !mediaShown) {
            EntryImmersiveComingUp(
                entry = entry,
                chapterName = if (noChapters) {
                    stringResource(entry.type.entryTypePresentation().noChildrenYetLabel)
                } else {
                    chapterName
                },
                modifier = Modifier.fillMaxSize(),
                actions = if (noChapters) {
                    {
                        Button(
                            label = stringResource(MR.strings.action_details),
                            onClick = { onEntryClick(entry) },
                            style = ButtonStyle.Text,
                            modifier = Modifier.mediaControl(),
                        )
                        onNextTitle?.let {
                            Button(
                                label = stringResource(MR.strings.browse_immersive_next),
                                onClick = it,
                                modifier = Modifier.mediaControl(),
                            )
                        }
                    }
                } else {
                    null
                },
            )
        }

        when (itemState) {
            is EntryImmersiveViewModel.ItemState.Ready -> {
                when (
                    val renderer = remember(itemState.handle, immersiveModel) {
                        immersiveModel.renderer(itemState.handle)
                    }
                ) {
                    is EntryImmersiveRendererResult.Available -> renderer.renderer.Content(
                        modifier = Modifier.fillMaxSize(),
                        active = isActive,
                        controlsVisible = controls.visible,
                        controlsBottomInset = controlsBottomInset,
                        onPagingBlockedChange = onPagingBlockedChange,
                        place = place,
                        onMediaWidthChange = { mediaWidth = it },
                        switches = switches,
                        onNextTitle = onNextTitle,
                    )
                    is EntryImmersiveRendererResult.Failed -> ReaderMediaLoadOverlay(
                        state = ReaderMediaLoadState.Failed(
                            errors.message(renderer.error),
                        ),
                        onRetry = onRetry,
                        onSignIn = errors.signIn(renderer.error),
                        skip = nextTitleSkip,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            is EntryImmersiveViewModel.ItemState.Error -> ReaderMediaLoadOverlay(
                state = ReaderMediaLoadState.Failed(
                    errors.message(itemState.throwable),
                ),
                onRetry = onRetry,
                onSignIn = errors.signIn(itemState.throwable),
                skip = nextTitleSkip,
                modifier = Modifier.fillMaxSize(),
            )
            is EntryImmersiveViewModel.ItemState.Inapplicable -> ReaderMediaLoadOverlay(
                state = ReaderMediaLoadState.Failed(stringResource(MR.strings.source_unsupported)),
                onRetry = onRetry,
                skip = nextTitleSkip,
                modifier = Modifier.fillMaxSize(),
            )
            is EntryImmersiveViewModel.ItemState.Unavailable -> when (itemState.reason) {
                EntryImmersiveUnavailableReason.SourceUnavailable -> ReaderMediaLoadOverlay(
                    state = ReaderMediaLoadState.Failed(stringResource(MR.strings.browse_video_feed_source_not_found)),
                    onRetry = onRetry,
                    skip = nextTitleSkip,
                    modifier = Modifier.fillMaxSize(),
                )
                // The title's cover above says so, with its way on
                EntryImmersiveUnavailableReason.NoReadingChild -> Unit
            }
            is EntryImmersiveViewModel.ItemState.Loading, null -> if (isActive) {
                ReaderMediaLoadOverlay(
                    state = ReaderMediaLoadState.Loading(),
                    showBackground = entry == null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        if (entry != null) {
            val entryActions = ImmersiveEntryActions(
                entry = entry,
                chapterName = chapterName,
                onOpenChapter = onOpenChapter?.let { open -> { open(place.current()) } },
                onLibraryAction = { onLibraryAction(entry) },
                libraryMenu = { libraryMenu(entry) },
                onDetails = { onEntryClick(entry) },
            )
            ImmersiveEntryKeys(actions = entryActions, enabled = isActive)
            ImmersiveOverlay(
                visible = controls.visible,
                contextLabel = contextLabel,
                contextSupportingLabel = contextSupportingLabel,
                contextLeadingContent = contextLeadingContent,
                onContextClick = onContextClick,
                // Every composed page has its own pill; only the shown one is where the switcher opens
                contextAnchor = contextAnchor?.takeIf { isActive },
                view = ImmersiveViewActions(
                    onRefresh = onRefresh,
                    refreshEnabled = refreshEnabled,
                    onBackToTop = onBackToTop.takeIf { showBackToTop },
                    fullScreen = fullScreen,
                    onExit = onExitImmersive,
                    mediaSwitches = switches.offered,
                ),
                entry = entryActions,
                mediaWidth = mediaWidth,
                onBottomOverlaySize = { bottomOverlayHeightPx = it },
                titleSteps = titleSteps,
            )
        }
    }
}

private const val LOAD_MORE_PAGE_THRESHOLD = 3

private const val PRELOAD_BEHIND = 1
