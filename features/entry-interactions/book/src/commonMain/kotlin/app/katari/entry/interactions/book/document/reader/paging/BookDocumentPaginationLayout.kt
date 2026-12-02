package app.katari.entry.interactions.book.document.reader.paging

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerItem
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentChapterSelection
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentTypography
import app.katari.presentation.kit.progress.LoadingIndicator
import tachiyomi.domain.entry.model.EntryChapter

/**
 * Measures rich rows on the UI thread; prose shaping and page assembly run in background preparation. [pageWidth] is
 * the width of one page of a two-page spread, null when a page takes the viewport.
 */
@Composable
internal fun BookDocumentPaginationLayout(
    items: List<BookDocumentViewerItem<EntryChapter>>,
    modifier: Modifier = Modifier,
    pageWidth: Dp? = null,
    content: @Composable (List<BookDocumentPage>) -> Unit,
) {
    val textMeasurer = rememberBookDocumentPageTextMeasurer(items)
    val columnWidth = LocalBookDocumentTypography.current.columnWidth(LocalDensity.current)
        .let { if (pageWidth != null) minOf(it, pageWidth) else it }
    SubcomposeLayout(modifier) { constraints ->
        val pageHeight = constraints.maxHeight.coerceAtLeast(1)
        // Pages are measured at the width their text is drawn at: the window's or the spread page's, up to the
        // reading column's
        val measuredWidth = constraints.maxWidth.coerceAtMost(columnWidth.roundToPx())
        val rowConstraints = Constraints(minWidth = measuredWidth, maxWidth = measuredWidth)
        val richHeights = buildMap {
            items.filterIsInstance<BookDocumentViewerItem.Block<EntryChapter>>().forEach { item ->
                when (item.content.content) {
                    is BookDocumentBlockContent.Text,
                    is BookDocumentBlockContent.Disclosure,
                    is BookDocumentBlockContent.Figure,
                    is BookDocumentBlockContent.Table,
                    -> return@forEach
                    else -> Unit
                }
                val height = subcompose(item.key) {
                    CompositionLocalProvider(LocalBookDocumentChapterSelection provides null) {
                        DisableSelection {
                            Box(Modifier.clearAndSetSemantics {}) {
                                BookDocumentPageFragmentContent(
                                    BookDocumentPageFragment(item),
                                    emptyMap(),
                                    { _, _ -> },
                                    {},
                                    {},
                                )
                            }
                        }
                    }
                }.single().measure(rowConstraints).height
                put(item.key, height)
            }
        }
        val viewport = subcompose("viewport") {
            val pages = preparedBookDocumentPages(items, measuredWidth, pageHeight, richHeights, textMeasurer)
            if (pages.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
            } else {
                content(pages)
            }
        }.single().measure(constraints)
        layout(constraints.maxWidth, pageHeight) { viewport.place(0, 0) }
    }
}
