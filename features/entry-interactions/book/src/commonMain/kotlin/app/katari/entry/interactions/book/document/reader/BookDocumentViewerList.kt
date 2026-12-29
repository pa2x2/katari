package app.katari.entry.interactions.book.document.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.reader.figure.prefetchBookDocumentFigureHeaders
import app.katari.entry.interactions.book.document.reader.input.detectReaderClicks
import app.katari.entry.interactions.book.document.reader.input.detectRepeatedClicks
import app.katari.entry.interactions.book.document.reader.table.BookDocumentTablePreparation
import app.katari.entry.interactions.book.document.reader.transition.LocalBookDocumentChapterTransitionMode
import app.katari.entry.interactions.book.document.reader.transition.LocalBookDocumentShownTransitions
import app.katari.entry.interactions.book.document.reader.transition.isSeamlessWhenNeededBoundary
import app.katari.entry.interactions.book.document.reader.vertical.LocalBookDocumentUprightGlyphs
import app.katari.entry.interactions.book.document.reader.vertical.bookDocumentLineLength
import app.katari.entry.interactions.book.document.reader.vertical.quarterTurned
import app.katari.entry.interactions.book.document.reader.vertical.standsUprightInVerticalText
import app.katari.presentation.kit.layout.ReadingColumn
import tachiyomi.domain.entry.model.EntryChapter

/** Owns the lazy item provider so logical chapter activation cannot invalidate unchanged rows. */
@Composable
internal fun BookDocumentViewerList(
    items: BookDocumentViewerDataset<EntryChapter>,
    state: LazyListState,
    selection: BookDocumentChapterSelection,
    chapterLoadState: (Long) -> BookDocumentChapterLoadState?,
    onAnchorClick: (BookDocumentSection<EntryChapter>, BookDocumentLinkTarget) -> Unit,
    onExternalLinkClick: (String) -> Unit,
    onReaderTap: () -> Unit,
    onTransitionRetry: (EntryChapter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnReaderTap by rememberUpdatedState(onReaderTap)
    val verticalText = LocalBookDocumentUprightGlyphs.current != null
    val sections = remember(items.identity) { items.current + items.next + items.previous }
    val transitionMode = LocalBookDocumentChapterTransitionMode.current
    val preparedChapterIds = remember(items.identity) { sections.map { it.owner.id }.toSet() }
    val shownTransitions = LocalBookDocumentShownTransitions.current
    LaunchedEffect(state, items, shownTransitions) {
        snapshotFlow { state.layoutInfo }.collect { info ->
            // A boundary joined seamlessly has a slot too, of no height
            info.visibleItemsInfo.filter { it.size > 0 }.forEach { slot ->
                val item = items.getOrNull(slot.index)?.takeIf { it.key == slot.key }
                if (item is BookDocumentViewerItem.Transition) shownTransitions.add(item.transition)
            }
        }
    }
    val _ = prefetchBookDocumentFigureHeaders(sections)
    BookDocumentTablePreparation(sections, modifier) {
        ReadingColumn(
            state = state,
            maxWidth = bookDocumentLineLength(),
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(selection) { detectRepeatedClicks { selection.handleReaderTap(currentOnReaderTap) } }
                .pointerInput(selection) { detectReaderClicks { selection.handleReaderTap(currentOnReaderTap) } }
                .semantics {
                    onClick {
                        selection.handleReaderTap(currentOnReaderTap)
                        true
                    }
                },
        ) {
            items(items, key = { it.key }) { item ->
                val transition = (item as? BookDocumentViewerItem.Transition)?.transition
                val destination = transition?.to
                val isSeamless = transition != null && destination != null &&
                    isSeamlessWhenNeededBoundary(
                        transitionMode,
                        transition,
                        destination.id in preparedChapterIds,
                        chapterLoadState(destination.id),
                        wasShown = transition in shownTransitions,
                    )
                val row = @Composable {
                    BookDocumentViewerRow(
                        item = item,
                        transitionDirection = transition?.direction,
                        loadState = destination?.let { chapterLoadState(it.id) },
                        onAnchorClick = onAnchorClick,
                        onExternalLinkClick = onExternalLinkClick,
                        onTransitionRetry = onTransitionRetry,
                        // A picture floating beside vertical columns would turn with them
                        wrapFloats = !verticalText,
                    )
                }
                when {
                    isSeamless -> Spacer(modifier = Modifier.fillMaxWidth())
                    // Turned back inside the turned list, at most as wide as the screen it fills
                    verticalText && item.standsUprightInVerticalText() -> Box(
                        Modifier.quarterTurned(clockwise = false) { state.layoutInfo.viewportSize.height },
                    ) {
                        CompositionLocalProvider(LocalBookDocumentUprightGlyphs provides null, content = row)
                    }
                    else -> row()
                }
            }
        }
    }
}
