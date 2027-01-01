package app.katari.entry.interactions.book.document.reader.paging

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerItem
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentChapterSelection
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentMeasuringOnly
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentTypography
import app.katari.entry.interactions.book.document.reader.figure.prefetchBookDocumentFigureHeaders
import app.katari.entry.interactions.book.document.reader.vertical.LocalBookDocumentVerticalText
import app.katari.entry.interactions.book.document.reader.vertical.bookDocumentLineLength
import app.katari.entry.interactions.book.document.reader.vertical.standsUprightInVerticalText
import app.katari.entry.interactions.book.document.resource.BookDocumentImageHeaders
import app.katari.presentation.kit.progress.LoadingIndicator
import tachiyomi.domain.entry.model.EntryChapter

/**
 * Measures rich rows on the UI thread; prose shaping and page assembly run in background preparation. [pageWidth] is
 * the width of one page of a two-page spread, null when a page takes the viewport. Vertical text is paged in its turned
 * frame, where a line runs down the page and lines stack from its right edge to its left.
 *
 * Pages are filled to fit inside [horizontalMargin] on each side, [topMargin], and [bottomMargin] above the row [footer]
 * takes at the bottom, which [content] gets as the padding each page keeps around its content, while it takes the whole
 * viewport: a page turned as a leaf turns with its margins and its footer. Every page's footer is as tall as [footer].
 */
@Composable
internal fun BookDocumentPaginationLayout(
    items: List<BookDocumentViewerItem<EntryChapter>>,
    horizontalMargin: Dp,
    topMargin: Dp,
    bottomMargin: Dp,
    footer: @Composable () -> Unit,
    pageWidth: Dp? = null,
    content: @Composable (pages: List<BookDocumentPage>, pagePadding: PaddingValues) -> Unit,
) {
    val textMeasurer = rememberBookDocumentPageTextMeasurer(items)
    val lineLength = bookDocumentLineLength()
    val verticalText = LocalBookDocumentVerticalText.current != null
    val sections = remember(items) {
        items.filterIsInstance<BookDocumentViewerItem.Block<EntryChapter>>().map { it.section }.distinctBy { it.key }
    }
    val readSections = prefetchBookDocumentFigureHeaders(sections)
    SubcomposeLayout { constraints ->
        val footerHeight = subcompose("footer", footer)
            .maxOfOrNull { it.measure(constraints.copy(minWidth = 0, minHeight = 0)).height } ?: 0
        val pagePadding = PaddingValues(
            start = horizontalMargin,
            top = topMargin,
            end = horizontalMargin,
            // From whole pixels, as the pages are filled to the height left in them
            bottom = (bottomMargin.roundToPx() + footerHeight).toDp(),
        )
        val inside = constraints.offset(
            horizontal = -horizontalMargin.roundToPx() * 2,
            vertical = -topMargin.roundToPx() - bottomMargin.roundToPx() - footerHeight,
        )
        val pageWidthPx = pageWidth?.roundToPx()?.coerceAtMost(inside.maxWidth) ?: inside.maxWidth
        val pageHeight = if (verticalText) pageWidthPx else inside.maxHeight.coerceAtLeast(1)
        // Pages are measured at the length their lines are drawn at: across the window's or the spread page's
        // width, or down its height for vertical text, up to the reading column's
        val measuredWidth = (if (verticalText) inside.maxHeight else pageWidthPx)
            .coerceAtMost(if (lineLength == Dp.Infinity) Constraints.Infinity else lineLength.roundToPx())
            .coerceAtLeast(1)
        val rowConstraints = Constraints(minWidth = measuredWidth, maxWidth = measuredWidth)
        val richHeights = buildMap {
            items.filterIsInstance<BookDocumentViewerItem.Block<EntryChapter>>().forEach { item ->
                if (item.content.content is BookDocumentBlockContent.Text) return@forEach
                val takesOwnPage = if (verticalText) {
                    item.standsUprightInVerticalText()
                } else {
                    item.takesPageOfItsOwn { resourceId ->
                        val loader = item.section.resourceLoader
                        loader != null && readSections[item.section.key] === loader &&
                            BookDocumentImageHeaders.cached(loader, resourceId) != null
                    }
                }
                if (takesOwnPage) return@forEach
                val height = subcompose(item.key) {
                    CompositionLocalProvider(
                        LocalBookDocumentChapterSelection provides null,
                        LocalBookDocumentMeasuringOnly provides true,
                    ) {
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
                content(pages, pagePadding)
            }
        }.single().measure(constraints)
        layout(constraints.maxWidth, constraints.maxHeight) { viewport.place(0, 0) }
    }
}
