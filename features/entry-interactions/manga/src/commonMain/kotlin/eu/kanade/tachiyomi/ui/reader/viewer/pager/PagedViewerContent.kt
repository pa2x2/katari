package eu.kanade.tachiyomi.ui.reader.viewer.pager

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import app.katari.entry.interactions.reader.eink.collectScreenOn
import app.katari.entry.interactions.reader.eink.eInkSwipeTurns
import app.katari.entry.interactions.viewer.EntryChildDirection
import app.katari.entry.interactions.viewer.single.FinishedSingleTitle
import app.katari.entry.viewer.chrome.ui.position.ReaderPageIndicator
import app.katari.entry.viewer.chrome.ui.position.ReaderUnderPages
import app.katari.entry.viewer.chrome.ui.tap.readerTapRole
import app.katari.presentation.kit.gesture.TapZoneRole
import app.katari.presentation.kit.layout.PageSpread
import app.katari.presentation.kit.pager.BookPager
import app.katari.presentation.kit.pager.PageBinding
import app.katari.presentation.kit.pager.joinsPageLeaf
import app.katari.presentation.kit.pager.rememberPageTurnState
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.rememberMotionScope
import app.katari.presentation.kit.window.currentWindowLayout
import eu.kanade.presentation.reader.ChapterTransitionPlacement
import eu.kanade.presentation.reader.ViewerChapterTransition
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ReaderViewerItem
import eu.kanade.tachiyomi.ui.reader.viewer.gesture.detectReaderTaps
import eu.kanade.tachiyomi.ui.reader.viewer.key
import eu.kanade.tachiyomi.ui.reader.viewer.tap.FollowTapZoneSettings
import eu.kanade.tachiyomi.ui.reader.viewer.tap.ReaderTapZonesOverlay
import eu.kanade.tachiyomi.ui.reader.viewer.tap.hidesTapZones
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/**
 * The paged viewer on screen: the slots in a pager turning [PagedViewer.direction], each a page, two facing pages or a
 * chapter transition. A tap or click anywhere goes to the tap zones of the whole pager, a double tap zooms the page
 * under it, a long press or right click opens its actions, the wheel scrolls and turns pages ([pagerWheel]), a
 * touchpad pinch zooms the page under the pointer ([pagerTouchpadPinch]), and a mouse drags pages as a finger does.
 * Pages read left or right turn as a book's leaves when the page turn setting asks for it.
 */
@Composable
internal fun PagedViewer.Content(modifier: Modifier = Modifier, tapZonesHeld: Boolean = false) {
    val viewer = this
    val scope = rememberMotionScope()
    DisposableEffect(viewer, scope) {
        composeScope = scope
        onDispose { if (composeScope === scope) composeScope = null }
    }

    val usesTwoPanes = currentWindowLayout().usesTwoPanes
    val pageLayout = settings.bindings.pagerPageLayout.state.collectAsState().value.effectiveValue
    LaunchedEffect(usesTwoPanes, pageLayout) { onSpreadConditionsChanged(usesTwoPanes) }
    val split = settings.bindings.dualPageSplitPaged.state.collectAsState().value.effectiveValue
    LaunchedEffect(split) { if (!split) onSplitTurnedOff() }
    LaunchedEffect(pagerState) { snapshotFlow { pagerState.settledPage }.collect(::onPageSettled) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress }.filter { !it }.collect { onIdle() }
    }

    val turns = rememberPageTurnState(pagerState)
    DisposableEffect(viewer, turns) {
        pageTurns = turns
        onDispose { if (pageTurns === turns) pageTurns = null }
    }
    // On an e-ink screen a swipe turns the page once it ends ([eInkSwipeTurns]) instead of the page following it
    val followsDrags = !eInkRefresh.collectScreenOn()
    val leaves = turnsLeaves(settings.bindings.pageTurn.state.collectAsState().value.effectiveValue)

    val tapMode = settings.bindings.pagerNavigationMode.state.collectAsState().value.effectiveValue
    val tapInversion = settings.bindings.pagerNavigationInverted.state.collectAsState().value.effectiveValue.ordinal
    FollowTapZoneSettings(tapZones, tapMode, tapInversion)

    val placements = remember(viewer) { PagerPlacements() }
    val haptics = LocalHapticFeedback.current

    fun pageAt(position: Offset): Pair<ReaderPage, Rect>? {
        val root = placements.root?.takeIf { it.isAttached } ?: return null
        val slot = currentSlot as? ReaderViewerItem.Page ?: return null
        val bounds = listOfNotNull(slot.page, slot.facing).mapNotNull { page ->
            placements.pages[page]?.takeIf { it.isAttached }?.let { page to root.localBoundingBoxOf(it) }
        }
        if (bounds.size < 2) return bounds.firstOrNull()
        // In the gap between facing pages, the nearer one
        val (left, right) = bounds.sortedBy { it.second.left }
        return if (position.x < (left.second.right + right.second.left) / 2f) left else right
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned {
                placements.root = it
                pagerSize = it.size
            }
            .hidesTapZones(tapZones)
            .pagerWheel(viewer) { pageAt(it) }
            .pagerTouchpadPinch(viewer) { pageAt(it) }
            // A leaf takes the mouse's drags itself
            .then(
                if (leaves) {
                    Modifier
                } else {
                    Modifier.pagerMouseDrags(pagerState, vertical, scope, enabled = { !eInkRefresh.screenOn })
                },
            )
            .eInkSwipeTurns(eInkRefresh, vertical, ::turnBySwipe)
            .pointerInput(viewer) {
                detectReaderTaps(
                    onTap = { position -> onTap(position, size, placements.root) },
                    onDoubleTap = { position ->
                        val (page, bounds) = pageAt(position) ?: return@detectReaderTaps
                        val zoom = zoomOf(page) ?: return@detectReaderTaps
                        scope.launch { zoom.toggleZoom(position - bounds.topLeft, settings.doubleTapMillis) }
                    },
                    onLongPress = { position ->
                        val page = pageAt(position)?.first ?: return@detectReaderTaps
                        if (onPageLongPress(page)) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onSecondaryClick = { position ->
                        val page = pageAt(position)?.first ?: return@detectReaderTaps
                        val window = placements.root?.takeIf { it.isAttached }?.localToWindow(position)
                            ?: return@detectReaderTaps
                        onPageSecondaryClick(page, window)
                    },
                )
            },
    ) {
        val slot: @Composable (Int) -> Unit = { index ->
            items.getOrNull(index)?.let { item ->
                Box(
                    modifier = Modifier
                        // A page zoomed past its slot would show around the smaller pages beside it
                        .clipToBounds()
                        // The pages beside this one wait out of view, where Tab mustn't go to their buttons
                        .focusProperties { canFocus = index == pagerState.currentPage },
                ) {
                    Slot(item, onPagePlaced = { page, coordinates -> placements.pages[page] = coordinates })
                }
            }
        }
        if (vertical) {
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                userScrollEnabled = followsDrags,
                key = { items.getOrNull(it)?.key ?: it },
            ) { slot(it) }
        } else {
            BookPager(
                state = turns,
                leaves = leaves,
                binding = if (direction == PagerDirection.RightToLeft) PageBinding.Right else PageBinding.Left,
                spread = spreadsGrouped,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = followsDrags,
                key = { items.getOrNull(it)?.key ?: it },
            ) { slot(it) }
        }
        ReaderTapZonesOverlay(
            zones = tapZones,
            page = { (currentSlot as? ReaderViewerItem.Page)?.page },
            mode = tapMode,
            vertical = vertical,
            rightToLeft = direction == PagerDirection.RightToLeft,
            inversion = tapInversion,
            held = tapZonesHeld,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Uses a tap at [position] in the pager, [size] large: for the text features if they take it, else its tap zone. */
private fun PagedViewer.onTap(position: Offset, size: IntSize, root: LayoutCoordinates?) {
    val window = root?.takeIf { it.isAttached }?.localToWindow(position)
    if (window != null && onTextTap(window.x, window.y)) return
    if (size.width <= 0 || size.height <= 0) return
    val role = readerTapRole(
        mode = settings.tapZones,
        vertical = vertical,
        inversion = settings.tapInversion.ordinal,
        x = position.x / size.width,
        y = position.y / size.height,
    )
    when (role) {
        TapZoneRole.Menu -> toggleMenu()
        TapZoneRole.Next -> moveToNext()
        TapZoneRole.Previous -> moveToPrevious()
        TapZoneRole.Right -> moveRight()
        TapZoneRole.Left -> moveLeft()
    }
}

@Composable
private fun PagedViewer.Slot(item: ReaderViewerItem, onPagePlaced: (ReaderPage, LayoutCoordinates) -> Unit) {
    when (item) {
        is ReaderViewerItem.Page -> {
            val facing = item.facing
            if (facing == null) {
                Box(Modifier.fillMaxSize()) {
                    PagerPage(
                        page = item.page,
                        viewer = this@Slot,
                        narrowedAgainst = null,
                        onPlaced = { onPagePlaced(item.page, it) },
                        modifier = Modifier.fillMaxSize(),
                    )
                    PageNumbers(item.page, facing = null, pageMiddles = null, Modifier.align(Alignment.BottomCenter))
                }
            } else {
                FacingPages(item, facing, onPagePlaced)
            }
        }
        is ReaderViewerItem.Transition -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val viewedTitle by singleTitle.title.collectAsState()
            if (viewedTitle != null) {
                FinishedSingleTitle(
                    singleTitle,
                    read = item.transition.from.read.collectAsState().value,
                    onAgain = ::openFirstPage,
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(KatariTheme.spacing.xxl),
                )
            } else {
                Box(Modifier.widthIn(max = KatariTheme.sizes.readableWidth).padding(KatariTheme.spacing.xxl)) {
                    ViewerChapterTransition(
                        transition = item.transition,
                        chapterFiles = chapterFiles,
                        displayMode = settings.bindings.chapterTransition.state.collectAsState().value.effectiveValue,
                        placement = ChapterTransitionPlacement.PAGER,
                        onRetry = ::requestTransitionChapterLoad,
                        onDownload = ::downloadTransitionChapter,
                        sourceFixer = sourceFixer,
                        onOpenLockedChapter = openLockedChapter,
                    )
                }
            }
            // A transition carries the number of the page it borders in the chapter being read
            val from by item.transition.from.stateFlow.collectAsState()
            val pages = (from as? ReaderChapter.State.Loaded)?.pages
            val bordered = when (item.transition.direction) {
                EntryChildDirection.PREVIOUS -> pages?.firstOrNull()
                EntryChildDirection.NEXT -> pages?.lastOrNull()
            }
            bordered?.let { PageNumbers(it, facing = null, pageMiddles = null, Modifier.align(Alignment.BottomCenter)) }
        }
    }
}

/**
 * Two facing pages, the earlier one on the reading direction's side. While the scale type fits whole pages, each is
 * as wide as its image at the slot's height and meets the other at the split, as a printed spread does. Each page's
 * background fills its whole side of the split.
 */
@Composable
private fun PagedViewer.FacingPages(
    item: ReaderViewerItem.Page,
    facing: ReaderPage,
    onPagePlaced: (ReaderPage, LayoutCoordinates) -> Unit,
) {
    val scaleType = PageScaleType.fromSetting(
        settings.bindings.imageScaleType.state.collectAsState().value.effectiveValue,
    )
    val narrow = scaleType == PageScaleType.FitScreen
    val rightToLeft = direction == PagerDirection.RightToLeft
    val (leftPage, rightPage) = if (rightToLeft) facing to item.page else item.page to facing
    val spread = remember(item) { SpreadPlacements() }
    Box(Modifier.fillMaxSize()) {
        PageSpread(Modifier.fillMaxSize().onGloballyPositioned { spread.spread = it }) {
            Pages(
                left = {
                    PagerPage(
                        page = leftPage,
                        viewer = this@FacingPages,
                        narrowedAgainst = if (narrow) AbsoluteAlignment.CenterRight else null,
                        onPlaced = {
                            onPagePlaced(leftPage, it)
                            spread.left = it
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                },
                right = {
                    PagerPage(
                        page = rightPage,
                        viewer = this@FacingPages,
                        narrowedAgainst = if (narrow) AbsoluteAlignment.CenterLeft else null,
                        onPlaced = {
                            onPagePlaced(rightPage, it)
                            spread.right = it
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                },
                modifier = Modifier.fillMaxSize(),
                meetAtSplit = true,
            )
        }
        PageNumbers(item.page, facing, spread.middles, Modifier.align(Alignment.BottomCenter))
    }
}

/**
 * The numbers of [page] and the [facing] page beside it at the bottom of their slot, which carries them, so they slide
 * with it and turn with its picture while they lie on it; none while the menu shows. Each leads with the upscaling
 * sparkle while its page upscales, which shows even while the setting hides the numbers. Facing pages narrower than
 * their halves give [pageMiddles], so each number sits under its own page.
 */
@Composable
private fun PagedViewer.PageNumbers(
    page: ReaderPage,
    facing: ReaderPage?,
    pageMiddles: Pair<Float, Float>?,
    modifier: Modifier = Modifier,
) {
    val showPageNumber by settings.bindings.showPageNumber.state.collectAsState()
    val enhancing by enhancingPages.collectAsState()
    val menuVisible by menuVisibleState()
    if (menuVisible) return
    // Collected, as the chapter's pages are not snapshot state and load apart from the slots showing them
    val chapter by page.chapter.stateFlow.collectAsState()
    val totalPages = (chapter as? ReaderChapter.State.Loaded)?.pages?.size ?: return
    val number: @Composable BoxScope.(ReaderPage) -> Unit = {
        ReaderPageIndicator(
            it.index + 1,
            totalPages,
            Modifier.align(Alignment.Center).joinsPageLeaf(),
            upscales = it in enhancing,
            showsNumber = showPageNumber.effectiveValue,
        )
    }
    ReaderUnderPages(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        facing = facing?.let { { number(it) } },
        rightToLeft = direction == PagerDirection.RightToLeft,
        pageMiddles = pageMiddles,
    ) {
        number(page)
    }
}

/** Where the root of the pager and each page shown sit, read by taps. */
private class PagerPlacements {
    var root: LayoutCoordinates? = null
    val pages = mutableMapOf<ReaderPage, LayoutCoordinates>()
}

/**
 * Where two facing pages sit in their spread, to report the middle of each as a fraction of its width for their
 * numbers.
 */
private class SpreadPlacements {
    var spread: LayoutCoordinates? = null
        set(value) {
            field = value
            update()
        }
    var left: LayoutCoordinates? = null
        set(value) {
            field = value
            update()
        }
    var right: LayoutCoordinates? = null
        set(value) {
            field = value
            update()
        }
    var middles by mutableStateOf<Pair<Float, Float>?>(null)
        private set

    private fun update() {
        val spread = spread?.takeIf { it.isAttached && it.size.width > 0 } ?: return
        val left = left?.takeIf { it.isAttached } ?: return
        val right = right?.takeIf { it.isAttached } ?: return
        val width = spread.size.width.toFloat()
        middles = spread.localBoundingBoxOf(left).center.x / width to spread.localBoundingBoxOf(right).center.x / width
    }
}
