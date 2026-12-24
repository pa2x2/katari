package app.katari.entry.interactions.book.document.reader

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.reader.input.BookDocumentKeyCommand
import app.katari.entry.interactions.book.document.reader.input.BookDocumentReaderKeys
import app.katari.entry.interactions.book.document.reader.input.bookDocumentKeyCommands
import app.katari.entry.interactions.book.document.reader.position.BookDocumentViewportGeometry
import app.katari.entry.interactions.book.document.reader.position.LocalBookDocumentViewportGeometry
import app.katari.entry.interactions.book.document.reader.vertical.LocalBookDocumentUprightGlyphs
import app.katari.entry.interactions.book.document.reader.vertical.LocalBookDocumentVerticalText
import app.katari.entry.interactions.book.document.reader.vertical.quarterTurned
import app.katari.entry.interactions.reader.eink.EInkRefreshState
import app.katari.entry.interactions.viewer.EntryChildWindow
import app.katari.presentation.kit.theme.rememberMotionScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.EntryChapter

/** Stable-key, adjacent-session vertical document stream. */
@Composable
internal fun BookDocumentEndlessViewer(
    currentChapter: EntryChapter,
    currentChapterId: Long,
    window: EntryChildWindow<EntryChapter>,
    loadedSections: Map<Long, BookDocumentPublicationSections<EntryChapter>>,
    loadStates: Map<Long, BookDocumentChapterLoadState>,
    navigationRequest: BookDocumentNavigationRequest?,
    textSizePercent: Int,
    chapterEnd: BookDocumentChapterEnd?,
    onLocation: (BookDocumentViewerLocation<EntryChapter>) -> Unit,
    onChapterBoundaryReached: (EntryChapter) -> Unit,
    onTransitionRetry: (EntryChapter) -> Unit,
    onChapterEndObservation: (EntryChapter, Boolean, Boolean) -> Unit,
    onAnchorMissing: (String) -> Unit,
    onInternalLinkClick: (BookDocumentSection<EntryChapter>, BookDocumentLinkTarget) -> Unit,
    onExternalLinkClick: (String) -> Unit,
    onScrollStarted: () -> Unit,
    onUserScrollStarted: () -> Unit,
    onReadOn: () -> Unit,
    onReaderTap: () -> Unit,
    chromeVisible: Boolean,
    keys: BookDocumentReaderKeys,
    animatesMoves: Boolean,
    eInkRefresh: EInkRefreshState,
    initialLocation: BookDocumentViewerLocation<EntryChapter>? = null,
    onViewportLocation: (BookDocumentViewerLocation<EntryChapter>) -> Unit = {},
    modifier: Modifier = Modifier,
    observeViewportExtent: Boolean = false,
) {
    val proposedItems = remember(window, loadedSections) {
        buildBookDocumentPublicationViewerItems(window, loadedSections, EntryChapter::id)
    }
    var items by remember { mutableStateOf(proposedItems) }
    val viewportGeometry = remember { BookDocumentViewportGeometry() }
    val currentOnViewportLocation by rememberUpdatedState(onViewportLocation)
    val currentSection = initialLocation?.section ?: loadedSections[currentChapterId]?.initialSection
    val initialIndex = currentSection?.let { section ->
        items.indexOfPosition(section.key, initialLocation?.position ?: section.initialPosition).coerceAtLeast(0)
    } ?: 0
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialIndex,
    )
    val currentObserveViewportExtent by rememberUpdatedState(observeViewportExtent)
    val currentItems by rememberUpdatedState(items)
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    val currentLoadedSections by rememberUpdatedState(loadedSections)
    val currentNavigationRequest by rememberUpdatedState(navigationRequest)
    val currentOnLocation by rememberUpdatedState(onLocation)
    val currentOnScrollStarted by rememberUpdatedState(onScrollStarted)
    val currentOnUserScrollStarted by rememberUpdatedState(onUserScrollStarted)
    val currentOnReadOn by rememberUpdatedState(onReadOn)
    val currentOnAnchorMissing by rememberUpdatedState(onAnchorMissing)
    val currentOnInternalLinkClick by rememberUpdatedState(onInternalLinkClick)
    val currentOnExternalLinkClick by rememberUpdatedState(onExternalLinkClick)
    val currentOnReaderTap by rememberUpdatedState(onReaderTap)
    val currentOnChapterBoundaryReached by rememberUpdatedState(onChapterBoundaryReached)
    val currentOnTransitionRetry by rememberUpdatedState(onTransitionRetry)
    val currentOnChapterEndObservation by rememberUpdatedState(onChapterEndObservation)
    val currentChapterEnd by rememberUpdatedState(chapterEnd)
    val currentLoadStates by rememberUpdatedState(loadStates)
    val currentTextSizePercent by rememberUpdatedState(textSizePercent)
    var observedDatasetIdentity by remember(listState) { mutableStateOf(items.identity) }
    var initialPositionRestored by remember(listState) { mutableStateOf(false) }
    var observedTextSizePercent by remember(listState) { mutableIntStateOf(textSizePercent) }
    var lastObservedLocation by remember(listState) {
        mutableStateOf<BookDocumentViewerLocation<EntryChapter>?>(null)
    }
    var textSizeReflowAnchor by remember(listState) {
        mutableStateOf<BookDocumentViewerLocation<EntryChapter>?>(null)
    }

    LaunchedEffect(proposedItems, listState) {
        if (proposedItems.identity == items.identity) return@LaunchedEffect
        val directionChangingTransitions = items.transitionKeysChangingDirection(proposedItems)
        val stableTailExpansion = items.isStablePrefixOf(proposedItems)
        val stableForwardAdvance = items.advancesToLoadedNext(proposedItems)
        val stableBackwardRetreat = items.retreatsToLoadedPrevious(proposedItems)
        snapshotFlow {
            (
                stableTailExpansion ||
                    stableForwardAdvance ||
                    stableBackwardRetreat ||
                    !listState.isScrollInProgress
                ) &&
                listState.layoutInfo.visibleItemsInfo.none { it.key in directionChangingTransitions }
        }
            .filter { ready -> ready }
            .first()
        items = proposedItems
    }

    val anchorClick = remember(listState) {
        { section: BookDocumentSection<EntryChapter>, link: BookDocumentLinkTarget ->
            when (link) {
                is BookDocumentLinkTarget.Anchor,
                is BookDocumentLinkTarget.Resource,
                is BookDocumentLinkTarget.Reference,
                -> currentOnInternalLinkClick(section, link)
                is BookDocumentLinkTarget.External -> currentOnAnchorMissing(link.url)
            }
        }
    }
    val externalLinkClick = remember { { url: String -> currentOnExternalLinkClick(url) } }
    val readerTap = remember { { currentOnReaderTap() } }
    val transitionRetry = remember { { chapter: EntryChapter -> currentOnTransitionRetry(chapter) } }
    val chapterLoadState = remember { { chapterId: Long -> currentLoadStates[chapterId] } }

    suspend fun scrollToSectionPosition(
        section: BookDocumentSection<EntryChapter>,
        position: app.katari.entry.interactions.book.document.model.BookDocumentPosition = section.initialPosition,
    ) {
        val index = items.indexOfPosition(section.key, position)
        if (index < 0) return
        listState.scrollToBookDocumentPosition(section.document, position, index)
    }

    SideEffect {
        if (
            items.identity != observedDatasetIdentity &&
            !listState.isScrollInProgress &&
            navigationRequest == null
        ) {
            val info = listState.layoutInfo
            bookDocumentViewerDatasetAnchor(
                items = items,
                visibleItems = info.visibleBookDocumentLayouts(),
                viewportStartOffset = info.viewportStartOffset,
            )?.let { anchor -> listState.requestScrollToItem(anchor.index, anchor.scrollOffset) }
        }
        observedDatasetIdentity = items.identity
    }

    LaunchedEffect(items) {
        if (!initialPositionRestored) {
            if (initialLocation != null) {
                listState.scrollToBookDocumentLine(
                    initialLocation.section,
                    initialLocation.position,
                    items.indexOfPosition(initialLocation.section.key, initialLocation.position),
                    viewportGeometry,
                )
            } else {
                currentSection?.let { scrollToSectionPosition(it) }
            }
            initialPositionRestored = true
        }
    }

    LaunchedEffect(textSizePercent, initialPositionRestored) {
        if (!initialPositionRestored || textSizePercent == observedTextSizePercent) return@LaunchedEffect
        val anchor = textSizeReflowAnchor ?: lastObservedLocation
        observedTextSizePercent = textSizePercent
        if (anchor == null) return@LaunchedEffect
        textSizeReflowAnchor = anchor
        scrollToSectionPosition(anchor.section, anchor.position)
        textSizeReflowAnchor = null
    }

    LaunchedEffect(currentChapterId, items, initialPositionRestored) {
        if (!initialPositionRestored) return@LaunchedEffect
        if (navigationRequest != null) return@LaunchedEffect
        val section = loadedSections[currentChapterId]?.initialSection ?: return@LaunchedEffect
        val visibleChapterIds = listState.layoutInfo.visibleItemsInfo.mapNotNull { layout ->
            (items.resolve(layout.index, layout.key) as? BookDocumentViewerItem.Block)?.section?.owner?.id
        }
        if (currentChapterId !in visibleChapterIds) {
            val index = items.indexOfPosition(section.key, section.initialPosition)
            if (index >= 0) scrollToSectionPosition(section)
        }
    }

    LaunchedEffect(navigationRequest, items, initialPositionRestored) {
        val request = navigationRequest ?: return@LaunchedEffect
        if (!initialPositionRestored) return@LaunchedEffect
        val section = loadedSections[request.chapterId]
            ?.sections
            ?.firstOrNull { it.key == request.sectionKey }
            ?: return@LaunchedEffect
        if (items.indexOfPosition(section.key, request.position) < 0) return@LaunchedEffect
        if (request.alignToPassage) {
            listState.scrollToBookDocumentPassage(section, request.position, items, viewportGeometry)
        } else {
            listState.scrollToBookDocumentLine(
                section,
                request.position,
                items.indexOfPosition(section.key, request.position),
                viewportGeometry,
            )
            if (request.centerLine) {
                // In what a search's on-screen keyboard leaves of the viewport
                val room = listState.layoutInfo.viewportSize.height - keyboard.getBottom(density)
                listState.scrollBy(-room / 2f)
            }
        }
        // Publish the settled viewport before acknowledging the request, so seek controls can
        // replace their optimistic value with measured progress without exposing the old position.
        val settledViewport = viewportGeometry.firstLocation(
            currentItems,
            listState.layoutInfo.visibleBookDocumentLayouts(),
            listState.layoutInfo.viewportStartOffset,
            includeViewportEnd = currentObserveViewportExtent,
        )
            ?: BookDocumentViewerLocation(
                section,
                request.position,
                section.document.document.progressionAt(request.position),
            )
        currentOnViewportLocation(settledViewport.copy(restoredNavigationId = request.id))
        // Explicit navigation owns this semantic observation. A viewport estimate may never equal
        // the exact target (especially at an edge), so it cannot acknowledge restoration itself.
        currentOnLocation(
            BookDocumentViewerLocation(
                section,
                request.position,
                section.document.document.progressionAt(request.position),
                restoredNavigationId = request.id,
            ),
        )
        // A centred target doesn't start the viewport, and a saved reading position is restored to
        // the top. Persist what is at the top so reopening shows this same view.
        withFrameNanos { }
        val info = listState.layoutInfo
        bookDocumentViewerLocation(
            currentItems,
            info.visibleBookDocumentLayouts(),
            info.viewportStartOffset,
            info.viewportEndOffset,
        )?.let(currentOnLocation)
    }

    LaunchedEffect(listState, items) {
        snapshotFlow {
            // Observe scrolling as well as text layout: coordinates alone retain their identity.
            listState.firstVisibleItemIndex
            listState.firstVisibleItemScrollOffset
            if (initialPositionRestored) {
                viewportGeometry.firstLocation(
                    currentItems,
                    listState.layoutInfo.visibleBookDocumentLayouts(),
                    listState.layoutInfo.viewportStartOffset,
                    includeViewportEnd = currentObserveViewportExtent,
                ) ?: bookDocumentViewerLocation(
                    currentItems,
                    listState.layoutInfo.visibleBookDocumentLayouts(),
                    listState.layoutInfo.viewportStartOffset,
                    listState.layoutInfo.viewportEndOffset,
                )
            } else {
                null
            }
        }.filterNotNull().distinctUntilChanged().collect { currentOnViewportLocation(it) }
    }
    LaunchedEffect(listState, items) {
        var observedLocation: BookDocumentViewerLocation<EntryChapter>? = null
        var observedTransition: EntryChapter? = null
        snapshotFlow {
            val info = listState.layoutInfo
            val visibleItems = info.visibleBookDocumentLayouts()
            BookDocumentReadingLayoutObservation(
                location = bookDocumentViewerLocation(
                    currentItems,
                    visibleItems,
                    info.viewportStartOffset,
                    info.viewportEndOffset,
                ),
                transition = bookDocumentViewerTransitionAtAnchor(
                    currentItems,
                    visibleItems,
                    info.viewportStartOffset,
                    info.viewportEndOffset,
                    listState.canScrollBackward,
                    listState.canScrollForward,
                )?.to,
            )
        }.collect { observation ->
            observation.location?.takeIf { it != observedLocation }?.let { location ->
                observedLocation = location
                if (
                    textSizeReflowAnchor == null &&
                    currentTextSizePercent == observedTextSizePercent
                ) {
                    lastObservedLocation = location
                }
                onLocation(location)
            }
            observation.transition?.takeIf { it != observedTransition }?.let { transition ->
                observedTransition = transition
                currentOnChapterBoundaryReached(transition)
            }
        }
    }
    LaunchedEffect(listState) {
        val travel = BookDocumentScrollTravel()
        snapshotFlow {
            listState.layoutInfo.takeIf { initialPositionRestored }?.let { it to (currentNavigationRequest != null) }
        }.filterNotNull().collect { (layout, navigating) ->
            if (navigating) {
                travel.landed(layout)
            } else if (travel.leftScreen(layout)) {
                currentOnReadOn()
            }
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { it }
            .collect {
                if (textSizeReflowAnchor == null && currentNavigationRequest == null) currentOnScrollStarted()
            }
    }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions
            .filterIsInstance<DragInteraction.Start>()
            .collect { currentOnUserScrollStarted() }
    }
    LaunchedEffect(listState, currentChapterId) {
        snapshotFlow {
            val info = listState.layoutInfo
            // Completion evidence is stream geometry: the bottom of the chapter's final block on
            // screen. The chapter-transition row's size and visibility play no part in it.
            ChapterEndLayoutObservation(
                currentChapterId,
                currentChapterEnd?.isVisibleIn(
                    currentItems,
                    info.visibleBookDocumentLayouts(),
                    info.viewportEndOffset,
                ) == true,
                listState.isScrollInProgress,
            )
        }.distinctUntilChanged().collect { observation ->
            if (currentChapter.id != observation.chapterId) return@collect
            currentOnChapterEndObservation(
                currentChapter,
                observation.chapterEndReached,
                observation.scrollInProgress,
            )
            if (observation.chapterEndReached && !observation.scrollInProgress) {
                withFrameNanos { }
                currentOnChapterEndObservation(currentChapter, true, false)
            }
        }
    }

    val scope = rememberMotionScope()
    val lineHeight = with(density) {
        (BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * LocalBookDocumentTypography.current.textScale).sp.toPx() * BODY_LINE_SPACING
    }
    val currentAnimatesMoves by rememberUpdatedState(animatesMoves)
    keys.ViewerMoves { command ->
        suspend fun moveBy(distance: Float): Float =
            if (currentAnimatesMoves) listState.animateScrollBy(distance) else listState.scrollBy(distance)

        // Only these whole-screen moves count toward an e-ink refresh, and only when they moved: a drag would refresh
        // mid-way through reading, and a key pressed at either end changes nothing
        suspend fun turnBy(distance: Float) {
            if (moveBy(distance) != 0f) eInkRefresh.onPageTurned()
        }
        val info = listState.layoutInfo
        val screen = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
        // The section read, as the position bar counts sections
        val sectionKey = lastObservedLocation?.section?.key
        val sectionIndices = currentItems.indices.filter { index ->
            sectionKey != null && (currentItems[index] as? BookDocumentViewerItem.Block)?.section?.key == sectionKey
        }
        scope.launch {
            when (command) {
                BookDocumentKeyCommand.ScrollDown -> {
                    val _ = moveBy(lineHeight * KEY_SCROLL_LINES)
                }
                BookDocumentKeyCommand.ScrollUp -> {
                    val _ = moveBy(-lineHeight * KEY_SCROLL_LINES)
                }
                // A screen on, the line that was last is the first, so reading goes on from it
                BookDocumentKeyCommand.NextPage -> turnBy(screen - lineHeight)
                BookDocumentKeyCommand.PreviousPage -> turnBy(-(screen - lineHeight))
                BookDocumentKeyCommand.ChapterStart -> sectionIndices.firstOrNull()?.let { listState.scrollToItem(it) }
                BookDocumentKeyCommand.ChapterEnd -> sectionIndices.lastOrNull()?.let { last ->
                    listState.scrollToItem(last)
                    val size = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == last }?.size ?: 0
                    listState.scrollBy(size - screen)
                }
                else -> Unit
            }
        }
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(chromeVisible) {
        // Keys go to the focused viewer; a selection takes focus into the text, and the menu into its bars
        if (!chromeVisible) focus.requestFocus()
    }

    val verticalGlyphs = LocalBookDocumentVerticalText.current
    CompositionLocalProvider(
        LocalBookDocumentViewportGeometry provides viewportGeometry,
        LocalBookDocumentUprightGlyphs provides verticalGlyphs,
    ) {
        BookDocumentChapterSelectionContainer(
            chapterId = currentChapterId,
            modifier = modifier
                // Vertical text scrolls as a list turned clockwise, so its columns run right to left; the viewport
                // is placed inside the turn, where the list's own lines run. Compose turns a touch's position with the
                // list but not a wheel's or touchpad's scroll, which the list reads on its own axis, the screen's up
                // and down, so the screen's sideways scroll drives it from outside the turn.
                .then(
                    if (verticalGlyphs != null) {
                        Modifier
                            .scrollable(listState, Orientation.Horizontal, reverseDirection = true)
                            .quarterTurned(clockwise = true)
                    } else {
                        Modifier
                    },
                )
                .onPlaced { viewportGeometry.viewport = it }
                .focusRequester(focus)
                .bookDocumentKeyCommands(keys, enabled = !chromeVisible)
                .focusable(),
        ) { selection ->
            BookDocumentViewerList(
                items = items,
                state = listState,
                selection = selection,
                chapterLoadState = chapterLoadState,
                onAnchorClick = anchorClick,
                onExternalLinkClick = externalLinkClick,
                onReaderTap = readerTap,
                onTransitionRetry = transitionRetry,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

// What ↓ and ↑ scroll, and about how tall a line of body text is for its size
private const val KEY_SCROLL_LINES = 3
private const val BODY_LINE_SPACING = 1.5f

private fun androidx.compose.foundation.lazy.LazyListLayoutInfo.visibleBookDocumentLayouts() =
    visibleItemsInfo.map {
        BookDocumentVisibleItemLayout(index = it.index, key = it.key, offset = it.offset, size = it.size)
    }

private fun <T> List<BookDocumentViewerItem<T>>.resolve(index: Int, key: Any): BookDocumentViewerItem<T>? =
    getOrNull(index)?.takeIf { it.key == key } ?: firstOrNull { it.key == key }

private data class ChapterEndLayoutObservation(
    val chapterId: Long,
    val chapterEndReached: Boolean,
    val scrollInProgress: Boolean,
)

private data class BookDocumentReadingLayoutObservation(
    val location: BookDocumentViewerLocation<EntryChapter>?,
    val transition: EntryChapter?,
)
