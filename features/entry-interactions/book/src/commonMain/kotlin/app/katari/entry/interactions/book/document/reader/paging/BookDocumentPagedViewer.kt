package app.katari.entry.interactions.book.document.reader.paging

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.reader.BookDocumentChapterEnd
import app.katari.entry.interactions.book.document.reader.BookDocumentChapterLoadState
import app.katari.entry.interactions.book.document.reader.BookDocumentChapterSelectionContainer
import app.katari.entry.interactions.book.document.reader.BookDocumentNavigationRequest
import app.katari.entry.interactions.book.document.reader.BookDocumentSection
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerItem
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerLocation
import app.katari.entry.interactions.book.document.reader.input.BookDocumentReaderKeys
import app.katari.entry.interactions.book.document.reader.input.detectReaderClicks
import app.katari.entry.interactions.book.document.reader.input.detectRepeatedClicks
import app.katari.entry.interactions.book.document.reader.vertical.LocalBookDocumentVerticalText
import app.katari.entry.interactions.book.document.reader.vertical.quarterTurned
import app.katari.entry.interactions.book.reader.BookReaderProgress
import app.katari.entry.interactions.reader.eink.EInkRefreshState
import app.katari.entry.interactions.reader.eink.collectScreenOn
import app.katari.entry.interactions.reader.eink.eInkSwipeTurns
import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.interactions.reader.settings.PageTurn
import app.katari.entry.viewer.chrome.ui.tap.readerTapRole
import app.katari.presentation.kit.gesture.TapZoneRole
import app.katari.presentation.kit.layout.PageSpreadScope
import app.katari.presentation.kit.pager.BookPager
import app.katari.presentation.kit.pager.PageBinding
import tachiyomi.domain.entry.model.EntryChapter

/**
 * Composes page content, selection and gestures using the paged navigation owner. With [spread], pages that are spreads
 * lay their two pages out on either side of it; a page alone in a spread takes the first side, and a chapter transition
 * the middle. Each page keeps [pagePadding] around its content and shows [pageFooter] at its foot with its numbers.
 */
@Composable
internal fun BookDocumentPagedViewer(
    pages: List<BookDocumentPage>,
    spread: PageSpreadScope?,
    pagePadding: PaddingValues,
    mode: BookDocumentReadingMode,
    initialLocation: BookDocumentViewerLocation<EntryChapter>?,
    navigationRequest: BookDocumentNavigationRequest?,
    loadStates: Map<Long, BookDocumentChapterLoadState>,
    tapZones: Int,
    tapInversion: Int,
    pageTurn: PageTurn,
    eInkRefresh: EInkRefreshState,
    volumeKeys: Boolean,
    invertVolumeKeys: Boolean,
    chromeVisible: Boolean,
    keys: BookDocumentReaderKeys,
    chapterEnd: BookDocumentChapterEnd?,
    onLocation: (BookDocumentViewerLocation<EntryChapter>) -> Unit,
    onChapterBoundaryReached: (EntryChapter) -> Unit,
    onTransitionRetry: (EntryChapter) -> Unit,
    onChapterEndObservation: (EntryChapter, Boolean, Boolean) -> Unit,
    onAnchorClick: (BookDocumentSection<EntryChapter>, BookDocumentLinkTarget) -> Unit,
    onExternalLinkClick: (String) -> Unit,
    onScrollStarted: () -> Unit,
    onUserScrollStarted: () -> Unit,
    onReadOn: () -> Unit,
    onReaderTap: () -> Unit,
    pageFooter: @Composable (BookReaderProgress.Page?) -> Unit,
    onViewportLocation: (BookDocumentViewerLocation<EntryChapter>) -> Unit = {},
) {
    val navigation = rememberBookDocumentPagedNavigation(
        pages, mode, initialLocation, navigationRequest,
        pageTurn, eInkRefresh, volumeKeys, invertVolumeKeys, chromeVisible, keys,
        chapterEnd,
        onLocation, onChapterBoundaryReached, onChapterEndObservation, onScrollStarted, onUserScrollStarted,
        onReadOn, onViewportLocation,
    )
    val pager = navigation.pager
    val vertical = mode == BookDocumentReadingMode.PAGED_VERTICAL
    val rtl = mode == BookDocumentReadingMode.PAGED_RTL
    val move = navigation.move
    val tap = { offset: Offset, size: IntSize ->
        when (readerTapRole(tapZones, vertical, tapInversion, offset.x / size.width, offset.y / size.height)) {
            TapZoneRole.Menu -> onReaderTap()
            TapZoneRole.Next -> move(1)
            TapZoneRole.Previous -> move(-1)
            TapZoneRole.Left -> move(if (rtl) 1 else -1)
            TapZoneRole.Right -> move(if (rtl) -1 else 1)
        }
    }
    val currentTap by rememberUpdatedState(tap)
    // The pager, which stays put, takes the mouse's quick clicks and those that come while pages turn: a turning page
    // slides out from under the mouse, so its own tap would never come, and its text would count them as a double click
    val modifier = navigation.modifier
        .pointerInput(pager) {
            detectRepeatedClicks(takesAll = { pager.isScrollInProgress }) { offset -> currentTap(offset, size) }
        }
        // Right to left lays the pager out reversed, where a swipe to the left brings the previous page
        .eInkSwipeTurns(eInkRefresh, vertical) { move(if (rtl) -it else it) }
    // On an e-ink screen a swipe turns the page once it ends ([eInkSwipeTurns]) instead of the page following it
    val followsDrags = !eInkRefresh.collectScreenOn()
    // Compose finds a touch in selectable text by subtracting where the text sits in its selection container, so the two
    // must not turn against each other: in vertical text the container turns with the text frames and the page turns
    // back inside it, which leaves the taps and upright pages the screen's way round
    val verticalText = LocalBookDocumentVerticalText.current != null
    val pageContent: @Composable (Int) -> Unit = { index ->
        val page = pages[index]
        val chapterId = page.ownerChapter.id
        Box(modifier = Modifier.fillMaxSize()) {
            BookDocumentChapterSelectionContainer(
                chapterId = chapterId,
                ownerIdentity = "book-page:${page.key}",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pagePadding)
                    .then(if (verticalText) Modifier.quarterTurned(clockwise = true) else Modifier),
            ) { selection ->
                LaunchedEffect(pager.currentPage) {
                    if (pager.currentPage != index) selection.clearSelection()
                }
                val content: @Composable (BookDocumentPage) -> Unit = {
                    BookDocumentPageContent(it, loadStates, onAnchorClick, onExternalLinkClick, onTransitionRetry)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (verticalText) Modifier.quarterTurned(clockwise = false) else Modifier)
                        .pointerInput(page.key) {
                            detectReaderClicks { offset ->
                                if (!selection.consumeSelectionTap()) currentTap(offset, size)
                            }
                        },
                ) {
                    val sides = page.singlePages
                    val isContent = page.fragments.first().item is BookDocumentViewerItem.Block
                    if (spread == null || !isContent) {
                        content(page)
                    } else {
                        val first: @Composable BoxScope.() -> Unit = { content(sides.first()) }
                        val second: @Composable BoxScope.() -> Unit = { sides.getOrNull(1)?.let { content(it) } }
                        spread.Pages(
                            left = if (rtl) second else first,
                            right = if (rtl) first else second,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
            val progress = remember(pages, index, rtl) { pages.pageProgress(index, rtl) }
            Box(modifier = Modifier.align(Alignment.BottomCenter)) { pageFooter(progress) }
        }
    }
    if (vertical) {
        VerticalPager(state = pager, modifier = modifier, userScrollEnabled = followsDrags, key = { pages[it].key }) {
            pageContent(it)
        }
    } else {
        BookPager(
            state = navigation.turns,
            leaves = navigation.leaves,
            binding = if (rtl) PageBinding.Right else PageBinding.Left,
            spread = spread != null,
            modifier = modifier,
            userScrollEnabled = followsDrags,
            reverseLayout = rtl,
            key = { pages[it].key },
        ) { pageContent(it) }
    }
}
