package app.katari.entry.interactions.book.document.reader.table

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLocaleList
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.layoutBookDocumentTable
import app.katari.entry.interactions.book.document.reader.BOOK_DOCUMENT_BASE_TEXT_SIZE_SP
import app.katari.entry.interactions.book.document.reader.BookDocumentSection
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentResourceLoader
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentTypography
import app.katari.entry.interactions.book.document.reader.box.boxedContentWidthPx
import app.katari.entry.interactions.book.document.reader.rememberBookDocumentFonts
import app.katari.entry.interactions.book.document.reader.theme.LocalBookDocumentAuthoredStyling
import app.katari.entry.interactions.book.document.reader.vertical.LocalBookDocumentUprightGlyphs
import app.katari.presentation.kit.theme.KatariTheme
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
    val layoutDirection = LocalLayoutDirection.current
    val localeList = LocalLocaleList.current
    val fontFamilyResolver = LocalFontFamilyResolver.current
    val typography = LocalBookDocumentTypography.current
    val textScale = typography.textScale
    val publisherStyles = LocalBookDocumentAuthoredStyling.current.enabled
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
        val cache =
            remember(
                columnWidth,
                density,
                layoutDirection,
                localeList,
                fontFamilyResolver,
                textScale,
                publisherStyles,
            ) {
                BookDocumentTableCache()
            }
        LaunchedEffect(cache, tables) { cache.retain(tables.map { it.second }) }
        tables.forEach { (section, block) ->
            key(section.key, block.id) {
                CompositionLocalProvider(LocalBookDocumentResourceLoader provides section.resourceLoader) {
                    val width = with(density) {
                        val slices = if (publisherStyles) {
                            section.boxIndex.slices(section.viewerBlockIndex(block.id))
                        } else {
                            emptyList()
                        }
                        val rowWidth = columnWidth - typography.blockInset.roundToPx() * 2
                        boxedContentWidthPx(slices, rowWidth, BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * textScale)
                            .coerceAtLeast(1)
                    }
                    PrepareTable(block, width, cache)
                }
            }
        }
        CompositionLocalProvider(LocalBookDocumentTableCache provides cache, content = content)
    }
}

@Composable
private fun PrepareTable(block: BookDocumentBlock, width: Int, cache: BookDocumentTableCache) {
    val table = block.content as BookDocumentBlockContent.Table
    val cells = remember(table) { table.rows.flatMap { it.cells } }
    val inlineStyles = remember(cells) { cells.flatMap { it.content.inlineStyles } }
    val fonts = rememberBookDocumentFonts(block.style.fontFamily, inlineStyles)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val localeList = LocalLocaleList.current
    val fontFamilyResolver = LocalFontFamilyResolver.current
    val typography = LocalBookDocumentTypography.current
    val textScale = typography.textScale
    LaunchedEffect(cache, block, width, fonts) {
        withContext(cache.dispatcher) {
            val grid = requireNotNull(table.rows.layoutBookDocumentTable())
            val texts = bookDocumentTableTexts(cells, block, fonts, textScale, density)
            val geometry = measureBookDocumentTable(
                grid,
                texts,
                BookDocumentTableTextMeasurer(density, layoutDirection, localeList, fontFamilyResolver),
                width,
                with(density) { KatariTheme.spacing.s.roundToPx() },
            )
            ensureActive()
            cache.put(block, width, fonts, geometry)
        }
    }
}
