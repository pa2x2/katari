package app.katari.entry.interactions.book.document.reader.paging

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.reader.BookDocumentChapterLoadState
import app.katari.entry.interactions.book.document.reader.BookDocumentSection
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerItem
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerRow
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentTypography
import app.katari.entry.interactions.book.document.reader.vertical.BookDocumentTextFrame
import app.katari.entry.interactions.book.document.reader.vertical.bookDocumentLineLength
import app.katari.entry.interactions.book.document.reader.vertical.standsUprightInVerticalText
import tachiyomi.domain.entry.model.EntryChapter

/**
 * [page] filling its place. In vertical text a page of text turns into columns ([BookDocumentTextFrame]), while one a
 * picture, a table or a chapter transition takes stays upright.
 */
@Composable
internal fun BookDocumentPageContent(
    page: BookDocumentPage,
    loadStates: Map<Long, BookDocumentChapterLoadState>,
    onAnchorClick: (BookDocumentSection<EntryChapter>, BookDocumentLinkTarget) -> Unit,
    onExternalLinkClick: (String) -> Unit,
    onTransitionRetry: (EntryChapter) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (page.fragments.none { it.item.standsUprightInVerticalText() }) {
        BookDocumentTextFrame(modifier.fillMaxSize()) {
            BookDocumentPageColumn(page, loadStates, onAnchorClick, onExternalLinkClick, onTransitionRetry)
        }
    } else {
        BookDocumentPageColumn(page, loadStates, onAnchorClick, onExternalLinkClick, onTransitionRetry, modifier)
    }
}

@Composable
private fun BookDocumentPageColumn(
    page: BookDocumentPage,
    loadStates: Map<Long, BookDocumentChapterLoadState>,
    onAnchorClick: (BookDocumentSection<EntryChapter>, BookDocumentLinkTarget) -> Unit,
    onExternalLinkClick: (String) -> Unit,
    onTransitionRetry: (EntryChapter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTransition = page.fragments.singleOrNull()?.item is BookDocumentViewerItem.Transition
    val columnWidth = bookDocumentLineLength()
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = columnWidth).fillMaxWidth()
                .then(if (page.scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .heightIn(min = maxHeight),
            verticalArrangement = if (isTransition) Arrangement.Center else Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            page.fragments.forEach { fragment ->
                BookDocumentPageFragmentContent(
                    fragment,
                    loadStates,
                    onAnchorClick,
                    onExternalLinkClick,
                    onTransitionRetry,
                )
            }
        }
    }
}

@Composable
internal fun BookDocumentPageFragmentContent(
    fragment: BookDocumentPageFragment,
    loadStates: Map<Long, BookDocumentChapterLoadState>,
    onAnchorClick: (BookDocumentSection<EntryChapter>, BookDocumentLinkTarget) -> Unit,
    onExternalLinkClick: (String) -> Unit,
    onTransitionRetry: (EntryChapter) -> Unit,
) {
    val item = fragment.item
    val rendered = if (item is BookDocumentViewerItem.Block && item.content.content is BookDocumentBlockContent.Text) {
        item.copy(
            content = fragment.renderedTextBlock(),
        )
    } else {
        item
    }
    val transition = (item as? BookDocumentViewerItem.Transition)?.transition
    BookDocumentViewerRow(
        item = rendered,
        transitionDirection = transition?.direction,
        loadState = transition?.to?.id?.let(loadStates::get),
        onAnchorClick = onAnchorClick,
        onExternalLinkClick = onExternalLinkClick,
        onTransitionRetry = onTransitionRetry,
        transitionVerticalPadding = 0.dp,
        startsPage = fragment.firstOnPage,
        endsPage = fragment.lastOnPage,
        continuesFromPreviousPage = fragment.start > 0,
        continuesOnNextPage = fragment.end < ((item as? BookDocumentViewerItem.Block)?.content?.logicalLength ?: 0),
    )
}
