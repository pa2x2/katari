package app.katari.entry.interactions.book.document.reader.paging

import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import app.katari.entry.interactions.book.document.reader.BookDocumentChapterEnd
import app.katari.entry.interactions.book.document.reader.BookDocumentNavigationRequest
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerItem
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerLocation
import app.katari.entry.interactions.book.document.reader.input.BookDocumentKeyCommand
import app.katari.entry.interactions.book.document.reader.input.BookDocumentReaderKeys
import app.katari.entry.interactions.book.document.reader.input.bookDocumentKeyCommands
import app.katari.entry.interactions.book.document.reader.input.pageWheel
import app.katari.entry.interactions.book.document.reader.transition.LocalBookDocumentShownTransitions
import app.katari.entry.interactions.reader.eink.EInkRefreshState
import app.katari.entry.interactions.reader.eink.collectScreenOn
import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.interactions.reader.settings.PageTurn
import app.katari.entry.interactions.viewer.EntryChildDirection
import app.katari.entry.interactions.viewer.EntryChildTransition
import app.katari.presentation.kit.pager.PageTurnState
import app.katari.presentation.kit.pager.rememberPageTurnState
import app.katari.presentation.kit.theme.rememberMotionScope
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.EntryChapter

/** Coordinates page turns and semantic restoration independently of page rendering and selection. */
@Composable
internal fun rememberBookDocumentPagedNavigation(
    pages: List<BookDocumentPage>,
    mode: BookDocumentReadingMode,
    initialLocation: BookDocumentViewerLocation<EntryChapter>?,
    navigationRequest: BookDocumentNavigationRequest?,
    pageTurn: PageTurn,
    eInkRefresh: EInkRefreshState,
    volumeKeys: Boolean,
    invertVolumeKeys: Boolean,
    chromeVisible: Boolean,
    keys: BookDocumentReaderKeys,
    chapterEnd: BookDocumentChapterEnd?,
    onLocation: (BookDocumentViewerLocation<EntryChapter>) -> Unit,
    onChapterBoundaryReached: (EntryChapter) -> Unit,
    onChapterEndObservation: (EntryChapter, Boolean, Boolean) -> Unit,
    onScrollStarted: () -> Unit,
    onUserScrollStarted: () -> Unit,
    onReadOn: () -> Unit,
    onViewportLocation: (BookDocumentViewerLocation<EntryChapter>) -> Unit,
): BookDocumentPagedNavigation {
    val anchor = remember { PageAnchor(initialLocation) }
    val initialIndex = initialLocation?.let { location ->
        pages.indexOfFirst { it.contains(location.section.key, location.position) }.coerceAtLeast(0)
    } ?: 0
    val pager = rememberPagerState(initialPage = initialIndex) { pages.size }
    val turns = rememberPageTurnState(pager)
    // Only pages read left or right turn as a book's leaves, and not on an e-ink screen, where every page jumps; pages
    // read downwards slide
    val leaves = pageTurn == PageTurn.BOOK && mode != BookDocumentReadingMode.PAGED_VERTICAL &&
        !eInkRefresh.collectScreenOn()
    val scope = rememberMotionScope()
    val rtl = mode == BookDocumentReadingMode.PAGED_RTL
    val currentOnLocation by rememberUpdatedState(onLocation)
    val currentOnViewportLocation by rememberUpdatedState(onViewportLocation)
    val currentOnChapterBoundaryReached by rememberUpdatedState(onChapterBoundaryReached)
    val currentOnChapterEndObservation by rememberUpdatedState(onChapterEndObservation)
    val currentChapterEnd by rememberUpdatedState(chapterEnd)
    val currentOnUserScrollStarted by rememberUpdatedState(onUserScrollStarted)
    val currentOnReadOn by rememberUpdatedState(onReadOn)
    val currentOnScrollStarted by rememberUpdatedState(onScrollStarted)
    val currentPageTurn by rememberUpdatedState(pageTurn)
    val currentLeaves by rememberUpdatedState(leaves)
    val shownTransitions = LocalBookDocumentShownTransitions.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(chromeVisible, mode, pager.currentPage) {
        // Selection takes focus inside a page. Return it to the stable pager when that page
        // changes, so subsequent keys still have a target after its selection container is disposed.
        if (!chromeVisible) focus.requestFocus()
    }

    // Chapter completion evidence is stream-relative: the settled page renders the tail of the
    // current chapter's final content block. The chapter-transition row and the transient
    // pagination window play no part in it. Pages away from the end still report their owning
    // chapter so a stale candidate resets.
    suspend fun observeChapterEnd(page: BookDocumentPage) {
        val chapterEndReached = currentChapterEnd?.let(page::endsChapterContent) == true
        currentOnChapterEndObservation(page.ownerChapter, chapterEndReached, false)
        if (chapterEndReached) {
            withFrameNanos { }
            currentOnChapterEndObservation(page.ownerChapter, true, false)
        }
    }

    fun move(delta: Int) {
        // A keyed page can retain its tap handler while adjacent chapters change the page window.
        if (pager.pageCount == 0) return
        // From the page a turn under way heads to, so quick turns each go a page further
        val destination = (pager.targetPage + delta).coerceIn(0, pager.pageCount - 1)
        if (destination == pager.targetPage) return
        currentOnUserScrollStarted()
        currentOnScrollStarted()
        scope.launch {
            when {
                currentPageTurn == PageTurn.OFF -> pager.scrollToPage(destination)
                currentLeaves -> turns.turnTo(destination)
                else -> pager.animateScrollToPage(destination)
            }
        }
    }

    LaunchedEffect(pages, navigationRequest) {
        val request = navigationRequest
        val target = if (request != null) {
            pages.indexOfFirst { it.contains(request.sectionKey, request.position) }
        } else {
            val sameTransition = pages.indexOfFirst {
                it.key == anchor.pageKey && it.fragments.first().item is BookDocumentViewerItem.Transition
            }
            when {
                sameTransition >= 0 -> sameTransition
                // A resolved boundary page disappears once its destination resolves. Keep the
                // direction of travel by settling on the destination content the boundary led to,
                // instead of bouncing back to the page the reader came from.
                else -> pages.resolvedBoundaryTargetIndex(anchor.settledTransition)
                    ?: anchor.location?.let { location ->
                        pages.indexOfFirst { it.contains(location.section.key, location.position) }
                    }
                    ?: -1
            }
        }
        val currentPageKey = pager.layoutInfo.visiblePagesInfo.firstOrNull { it.index == pager.currentPage }?.key
        val visiblePage = pages.firstOrNull { it.key == currentPageKey }
        val visiblePageRetained = request == null && visiblePage != null &&
            (
                pager.isScrollInProgress ||
                    anchor.location?.let { visiblePage.contains(it.section.key, it.position) } != false
                )
        // Pager preserves keyed pages when neighbours load. A competing scrollToPage during
        // a user drag is cancelled by the gesture and would also cancel our location observer.
        if (target >= 0 && !visiblePageRetained) pager.scrollToPage(target)
        // The first page settled after the pages change is the same passage laid out again (a new text size, or a
        // chapter boundary resolving into the chapter it led to), not a turn; after a jump it is the page jumped to
        var settlesAreTurns = request != null
        snapshotFlow {
            val visibleKey = pager.layoutInfo.visiblePagesInfo.firstOrNull { it.index == pager.settledPage }?.key
            visibleKey to pager.isScrollInProgress
        }.collect { (visibleKey, moving) ->
            if (moving) return@collect
            val index = pages.indexOfFirst { it.key == visibleKey }
            val page = pages.getOrNull(index) ?: return@collect
            // Two pages side by side are one pager page, so a spread counts once
            if (settlesAreTurns && anchor.pageKey != null && anchor.pageKey != page.key) eInkRefresh.onPageTurned()
            settlesAreTurns = true
            anchor.pageKey = page.key
            val transition = (page.fragments.first().item as? BookDocumentViewerItem.Transition)?.transition
            anchor.settledTransition = transition
            if (transition != null) {
                shownTransitions.add(transition)
                transition.to?.let(currentOnChapterBoundaryReached)
            } else {
                val first = page.fragments.first()
                val section = requireNotNull(first.section)
                val requestedPosition = request?.takeIf { page.contains(it.sectionKey, it.position) }?.position
                // Keep the semantic passage through repeated font/viewport changes. Publishing the
                // new page's start on each reflow would gradually walk backwards through the book.
                val retainedPosition = anchor.location?.takeIf {
                    page.contains(it.section.key, it.position)
                }?.position
                val position = requestedPosition ?: retainedPosition ?: requireNotNull(first.position)
                if (requestedPosition == null && retainedPosition == null && anchor.location != null) currentOnReadOn()
                val document = section.document.document
                val last = page.fragments.last()
                val lastBlock = last.item as BookDocumentViewerItem.Block
                val endPosition = app.katari.entry.interactions.book.document.model.BookDocumentPosition(
                    lastBlock.content.id,
                    last.end,
                )
                val location = BookDocumentViewerLocation(
                    section,
                    position,
                    document.progressionAt(position),
                    document.progressionAt(endPosition),
                    restoredNavigationId = request?.id,
                )
                anchor.location = location
                currentOnLocation(location)
                currentOnViewportLocation(location)
            }
            observeChapterEnd(page)
        }
    }
    LaunchedEffect(pager, turns) {
        merge(pager.interactionSource.interactions, turns.interactionSource.interactions)
            .filterIsInstance<DragInteraction.Start>()
            .collect {
                currentOnUserScrollStarted()
                currentOnScrollStarted()
            }
    }
    keys.ViewerMoves { command ->
        // The section the page starts in, as the position bar counts sections
        val sectionKey = pages.getOrNull(pager.targetPage)?.fragments?.first()?.section?.key
        fun inSection(page: BookDocumentPage) = sectionKey != null && page.fragments.first().section?.key == sectionKey
        when (command) {
            BookDocumentKeyCommand.PageRight -> move(if (rtl) -1 else 1)
            BookDocumentKeyCommand.PageLeft -> move(if (rtl) 1 else -1)
            BookDocumentKeyCommand.NextPage, BookDocumentKeyCommand.ScrollDown -> move(1)
            BookDocumentKeyCommand.PreviousPage, BookDocumentKeyCommand.ScrollUp -> move(-1)
            BookDocumentKeyCommand.ChapterStart -> pages.indexOfFirst(::inSection)
                .takeIf { it >= 0 }?.let { move(it - pager.targetPage) }
            BookDocumentKeyCommand.ChapterEnd -> pages.indexOfLast(::inSection)
                .takeIf { it >= 0 }?.let { move(it - pager.targetPage) }
            else -> Unit
        }
    }
    val modifier = Modifier
        .fillMaxSize()
        .pageWheel(pager, rtl, ::move)
        .focusRequester(focus)
        .bookDocumentKeyCommands(keys, enabled = !chromeVisible) { event ->
            val forward = when (event.key) {
                Key.VolumeDown -> !invertVolumeKeys
                Key.VolumeUp -> invertVolumeKeys
                else -> null
            }
            forward?.takeIf { volumeKeys }
                ?.let { if (it) BookDocumentKeyCommand.NextPage else BookDocumentKeyCommand.PreviousPage }
        }
        .focusable()
    return BookDocumentPagedNavigation(pager, turns, leaves, modifier, ::move)
}

/** The pager and what turns its pages as a book's leaves while [leaves], and the moves keys, taps and the wheel make. */
internal class BookDocumentPagedNavigation(
    val pager: PagerState,
    val turns: PageTurnState,
    val leaves: Boolean,
    val modifier: Modifier,
    val move: (Int) -> Unit,
)

/**
 * The page a vanished chapter boundary resolves into: the destination content it was leading to,
 * taken from the reader's direction of travel. The first page of the chapter a NEXT boundary led
 * to, or the last page of the chapter a PREVIOUS boundary led back to. Null when the destination
 * content is not part of the pages, so the caller falls back to the last content location.
 */
internal fun List<BookDocumentPage>.resolvedBoundaryTargetIndex(
    transition: EntryChildTransition<EntryChapter>?,
): Int? {
    val destinationId = transition?.to?.id ?: return null
    return when (transition.direction) {
        EntryChildDirection.NEXT -> indexOfFirst { it.fragments.first().section?.owner?.id == destinationId }
        EntryChildDirection.PREVIOUS -> indexOfLast { it.fragments.first().section?.owner?.id == destinationId }
    }.takeIf { it >= 0 }
}

private class PageAnchor(
    var location: BookDocumentViewerLocation<EntryChapter>? = null,
    var pageKey: String? = null,
    var settledTransition: EntryChildTransition<EntryChapter>? = null,
)
