package app.katari.entry.interactions.book.document.reader

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.reader.input.BookDocumentReaderKeys
import app.katari.entry.interactions.book.document.reader.paging.BookDocumentPage
import app.katari.entry.interactions.book.document.reader.paging.BookDocumentPagedViewer
import app.katari.entry.interactions.book.document.reader.paging.BookDocumentPaginationLayout
import app.katari.entry.interactions.book.document.reader.paging.paginationGroup
import app.katari.entry.interactions.book.document.reader.paging.paginationWindow
import app.katari.entry.interactions.book.document.reader.paging.pairedIntoSpreads
import app.katari.entry.interactions.book.document.reader.paging.withoutResolvedBoundaries
import app.katari.entry.interactions.book.document.reader.table.BookDocumentTablePreparation
import app.katari.entry.interactions.book.document.reader.transition.LocalBookDocumentChapterTransitionMode
import app.katari.entry.interactions.book.document.reader.vertical.LocalBookDocumentVerticalText
import app.katari.entry.interactions.book.reader.BookReaderProgress
import app.katari.entry.interactions.reader.eink.EInkRefreshState
import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.interactions.reader.settings.ReaderPageLayout
import app.katari.entry.interactions.viewer.EntryChildWindow
import app.katari.presentation.kit.layout.PageSpread
import app.katari.presentation.kit.layout.PageSpreadScope
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.currentWindowLayout
import tachiyomi.domain.entry.model.EntryChapter

/** Switches rendering modes around the first visible line, independently of reading-progress observations. */
@Composable
internal fun BookDocumentModeViewport(
    currentChapter: EntryChapter,
    currentChapterId: Long,
    window: EntryChildWindow<EntryChapter>,
    loadedSections: Map<Long, BookDocumentPublicationSections<EntryChapter>>,
    loadStates: Map<Long, BookDocumentChapterLoadState>,
    navigationRequest: BookDocumentNavigationRequest?,
    textSizePercent: Int,
    onLocation: (BookDocumentViewerLocation<EntryChapter>) -> Unit,
    onChapterBoundaryReached: (EntryChapter) -> Unit,
    onTransitionRetry: (EntryChapter) -> Unit,
    onChapterEndObservation: (EntryChapter, Boolean, Boolean) -> Unit,
    onAnchorMissing: (String) -> Unit,
    onInternalLinkClick: (BookDocumentSection<EntryChapter>, BookDocumentLinkTarget) -> Unit,
    onExternalLinkClick: (String) -> Unit,
    onScrollStarted: () -> Unit,
    onUserScrollStarted: () -> Unit,
    onReaderTap: () -> Unit,
    mode: BookDocumentReadingMode,
    pageLayout: ReaderPageLayout,
    tapZones: Int,
    inversion: Int,
    animation: Boolean,
    volume: Boolean,
    invertVolume: Boolean,
    chromeVisible: Boolean,
    keys: BookDocumentReaderKeys,
    eInkRefresh: EInkRefreshState,
    modifier: Modifier = Modifier,
    onPageProgress: (BookReaderProgress.Page?) -> Unit = {},
    onSeekPages: (List<BookDocumentPage>) -> Unit = {},
    onViewportLocation: (BookDocumentViewerLocation<EntryChapter>) -> Unit = {},
) {
    val anchor = rememberSaveable(saver = BookDocumentViewportAnchor.Saver) { BookDocumentViewportAnchor() }
    anchor.resolve(loadedSections)
    val observeViewport: (BookDocumentViewerLocation<EntryChapter>) -> Unit = {
        anchor.location = it
        onViewportLocation(it)
    }
    // Chapter-completion evidence: content end of the current chapter. Computed here so both
    // reading modes observe the same content, never the chapter-transition row.
    val chapterEnd = remember(window, loadedSections) {
        bookDocumentChapterEnd(window, loadedSections)
    }
    if (mode == BookDocumentReadingMode.SCROLL) {
        SideEffect { onSeekPages(emptyList()) }
        BookDocumentEndlessViewer(
            currentChapter, currentChapterId, window, loadedSections, loadStates, navigationRequest, textSizePercent,
            chapterEnd, onLocation, onChapterBoundaryReached, onTransitionRetry, onChapterEndObservation,
            onAnchorMissing, onInternalLinkClick,
            onExternalLinkClick, onScrollStarted, onUserScrollStarted, onReaderTap,
            chromeVisible = chromeVisible,
            keys = keys,
            animatesMoves = animation,
            eInkRefresh = eInkRefresh,
            initialLocation = anchor.location,
            onViewportLocation = observeViewport,
            modifier = modifier,
            observeViewportExtent = chromeVisible,
        )
    } else {
        val items = remember(window, loadedSections) {
            buildBookDocumentPublicationViewerItems(window, loadedSections, EntryChapter::id)
        }
        val initialLocation = anchor.location ?: loadedSections[currentChapterId]?.initialSection?.let { section ->
            BookDocumentViewerLocation(
                section,
                section.initialPosition,
                section.document.document.progressionAt(section.initialPosition),
            )
        }
        var centerGroup by remember { mutableStateOf<String?>(null) }
        val center = anchor.location ?: initialLocation
        val centerIndex = center?.let { items.indexOfPosition(it.section.key, it.position) }?.coerceAtLeast(0) ?: 0
        val visibleItems = remember(items, centerGroup) { items.paginationWindow(centerIndex) }
        val pagedLocationChanged = { location: BookDocumentViewerLocation<EntryChapter> ->
            onLocation(location)
            val index = items.indexOfPosition(location.section.key, location.position)
            if (index >= 0) centerGroup = items[index].paginationGroup()
        }
        val requestedIndex = navigationRequest?.let { items.indexOfPosition(it.sectionKey, it.position) }
        val windowItems = if (requestedIndex != null && requestedIndex >= 0) {
            remember(items, requestedIndex) { items.paginationWindow(requestedIndex) }
        } else {
            visibleItems
        }
        val transitionDisplayMode = LocalBookDocumentChapterTransitionMode.current
        val pageItems = remember(windowItems, transitionDisplayMode, loadStates, loadedSections) {
            windowItems.withoutResolvedBoundaries(
                transitionDisplayMode,
                loadedSections.keys,
                loadStates::get,
            )
        }
        val verticalText = LocalBookDocumentVerticalText.current != null
        val blockInset = LocalBookDocumentTypography.current.blockInset
        val tableSections = pageItems.mapNotNull {
            (it as? BookDocumentViewerItem.Block)?.section
        }.distinctBy { it.key }
        val paged = @Composable { spread: PageSpreadScope?, tablesModifier: Modifier ->
            BookDocumentTablePreparation(tableSections, tablesModifier, pageWidth = spread?.pageWidth) {
                BookDocumentPaginationLayout(
                    pageItems,
                    // Vertical columns run to the page's sides, where lines keep a margin at their ends
                    if (verticalText) {
                        Modifier.padding(horizontal = blockInset, vertical = KatariTheme.spacing.m)
                    } else {
                        Modifier.padding(vertical = KatariTheme.spacing.m)
                    },
                    pageWidth = spread?.pageWidth,
                ) { pages ->
                    // The seek slider counts the book's pages, so its numbers match the ones under them
                    SideEffect { onSeekPages(pages) }
                    val shown = if (spread != null) remember(pages) { pages.pairedIntoSpreads() } else pages
                    BookDocumentPagedViewer(
                        shown, spread, mode, initialLocation, navigationRequest, loadStates,
                        tapZones, inversion, animation, eInkRefresh,
                        volume, invertVolume, chromeVisible, keys,
                        chapterEnd,
                        pagedLocationChanged, onChapterBoundaryReached, onTransitionRetry, onChapterEndObservation,
                        onInternalLinkClick,
                        onExternalLinkClick, onScrollStarted, onUserScrollStarted, onReaderTap,
                        onViewportLocation = observeViewport,
                        onPageProgress = onPageProgress,
                    )
                }
            }
        }
        val showsSpread = mode.isHorizontallyPaged && pageLayout == ReaderPageLayout.AUTOMATIC &&
            currentWindowLayout().usesTwoPanes
        if (showsSpread) {
            PageSpread(modifier) { paged(this, Modifier) }
        } else {
            paged(null, modifier)
        }
    }
}
