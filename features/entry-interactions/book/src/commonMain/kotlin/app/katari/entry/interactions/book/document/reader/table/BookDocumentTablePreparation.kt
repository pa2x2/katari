package app.katari.entry.interactions.book.document.reader.table

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.layoutBookDocumentTable
import app.katari.entry.interactions.book.document.reader.BOOK_DOCUMENT_BASE_TEXT_SIZE_SP
import app.katari.entry.interactions.book.document.reader.BookDocumentSection
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentResourceLoader
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentTypography
import app.katari.entry.interactions.book.document.reader.box.boxedContentWidthPx
import app.katari.entry.interactions.book.document.reader.box.placement
import app.katari.entry.interactions.book.document.reader.rememberBookDocumentFonts
import app.katari.entry.interactions.book.document.reader.vertical.LocalBookDocumentUprightGlyphs
import app.katari.presentation.kit.layout.BoxWithConstraints
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Prepares table geometry when sections arrive, before lazy scrolling needs their cells. [pageWidth] is the width of one
 * page of a two-page spread, null when a page takes the viewport.
 */
@Composable
internal fun <T> BookDocumentTablePreparation(
    sections: List<BookDocumentSection<T>>,
    modifier: Modifier = Modifier,
    pageWidth: Dp? = null,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val typography = LocalBookDocumentTypography.current
    val environment = rememberBookDocumentTableEnvironment()
    val tables = remember(sections) {
        sections.flatMap { section ->
            section.document.blocks.filter { it.content is BookDocumentBlockContent.Table }.map { section to it }
        }
    }
    val verticalFrame = LocalBookDocumentUprightGlyphs.current != null
    BoxWithConstraints(modifier) {
        // Tables are laid out in the reading column: as wide as the window or the spread page, up to the column's width.
        // Inside a vertical frame a table stands upright, so it spans the frame's height, which is the window's width.
        val columnWidth = with(density) {
            val column = typography.columnWidth(density).let { if (pageWidth != null) minOf(it, pageWidth) else it }
            (if (verticalFrame) constraints.maxHeight else constraints.maxWidth).coerceAtMost(column.roundToPx())
        }
        val cache = remember(columnWidth, environment) { BookDocumentTableCache() }
        LaunchedEffect(cache, tables) { cache.retain(tables.map { it.second }) }
        tables.forEach { (section, block) ->
            key(section.key, block.id) {
                CompositionLocalProvider(LocalBookDocumentResourceLoader provides section.resourceLoader) {
                    val width = with(density) {
                        val (slices) = typography.placement(
                            section.boxIndex,
                            section.viewerBlockIndex(block.id),
                            environment.publisherStyles,
                        )
                        val rowWidth = columnWidth - typography.blockInset.roundToPx() * 2
                        boxedContentWidthPx(slices, rowWidth, BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * typography.textScale)
                            .coerceAtLeast(1)
                    }
                    PrepareTable(block, width, cache, environment)
                }
            }
        }
        CompositionLocalProvider(LocalBookDocumentTableCache provides cache, content = content)
    }
}

@Composable
private fun PrepareTable(
    block: BookDocumentBlock,
    width: Int,
    cache: BookDocumentTableCache,
    environment: BookDocumentTableEnvironment,
) {
    val table = block.content as BookDocumentBlockContent.Table
    val fonts = rememberBookDocumentFonts(block)
    LaunchedEffect(cache, block, width, fonts) {
        withContext(cache.dispatcher) {
            val grid = requireNotNull(table.rows.layoutBookDocumentTable())
            val geometry = environment.measure(block, grid, fonts, width)
            ensureActive()
            cache.put(block, width, fonts, geometry)
        }
    }
}
