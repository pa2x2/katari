package app.katari.entry.interactions.book.document.reader.table

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentItemAlignment
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.model.layoutBookDocumentTable
import app.katari.entry.interactions.book.document.reader.BookDocumentRichTextRenderer
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentTypography
import app.katari.entry.interactions.book.document.reader.box.BookDocumentBoxSlice
import app.katari.entry.interactions.book.document.reader.box.bookDocumentBoxDecoration
import app.katari.entry.interactions.book.document.reader.box.textBackdrop
import app.katari.entry.interactions.book.document.reader.theme.LocalBookDocumentAuthoredStyling
import app.katari.entry.interactions.book.document.reader.theme.LocalBookDocumentReaderPalette
import app.katari.entry.interactions.book.document.reader.theme.LocalBookDocumentTextBackdrop
import app.katari.presentation.kit.layout.BoxWithConstraints

/** Selectable native-text projection of a bounded semantic table. */
@Composable
internal fun BookDocumentTableRenderer(
    content: BookDocumentBlockContent.Table,
    block: BookDocumentBlock,
    selectionIdentity: String,
    onAnchorClick: (BookDocumentLinkTarget) -> Unit,
    onExternalLinkClick: (String) -> Unit,
) {
    val preparedWidth = LocalBookDocumentTableCache.current?.readingWidth(block)
    if (preparedWidth != null) {
        // The reading-window host already resolved this top-level block's width. Keeping cells
        // in normal composition lets lazy prefetch pause their creation between frames.
        val width = with(LocalDensity.current) { preparedWidth.toDp() }
        Box(Modifier.fillMaxWidth()) {
            TableContent(content, block, selectionIdentity, onAnchorClick, onExternalLinkClick, width)
        }
    } else {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            TableContent(content, block, selectionIdentity, onAnchorClick, onExternalLinkClick, maxWidth)
        }
    }
}

@Composable
private fun TableContent(
    content: BookDocumentBlockContent.Table,
    block: BookDocumentBlock,
    selectionIdentity: String,
    onAnchorClick: (BookDocumentLinkTarget) -> Unit,
    onExternalLinkClick: (String) -> Unit,
    viewportWidth: Dp,
) {
    val palette = LocalBookDocumentReaderPalette.current
    val styling = LocalBookDocumentAuthoredStyling.current
    val typography = LocalBookDocumentTypography.current
    val tableTypography = remember(typography) { typography.forTables() }
    val drawnAsBook = content.drawnAsBook(styling.enabled)
    val grid = remember(content.rows) { requireNotNull(content.rows.layoutBookDocumentTable()) }
    Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
        val cells = remember(content.rows) {
            content.rows.flatMapIndexed { rowIndex, row -> row.cells.indices.map { rowIndex to it } }
        }
        val surface = LocalBookDocumentTextBackdrop.current
        val panel = if (drawnAsBook) Modifier else Modifier.background(palette.fill)
        BookDocumentTableGrid(grid, block, viewportWidth, panel) { index ->
            val (rowIndex, cellIndex) = cells[index]
            val row = content.rows[rowIndex]
            val cell = row.cells[cellIndex]
            val frame = content.cellFrame(cell, styling.enabled, typography.textScale)
            val slices = remember(cell) { listOf(BookDocumentBoxSlice(cell.box, opens = true, closes = true)) }
            CompositionLocalProvider(
                LocalBookDocumentTypography provides tableTypography,
                LocalBookDocumentTextBackdrop provides slices.textBackdrop(styling, surface),
            ) {
                Box(
                    modifier = Modifier
                        .then(
                            if (styling.enabled) {
                                Modifier.bookDocumentBoxDecoration(cell.box, styling, surface)
                            } else {
                                Modifier
                            },
                        )
                        .padding(frame.left, frame.top, frame.right, frame.bottom),
                    contentAlignment = when (cell.verticalAlignment) {
                        BookDocumentItemAlignment.START, BookDocumentItemAlignment.STRETCH -> Alignment.TopStart
                        BookDocumentItemAlignment.CENTER -> Alignment.CenterStart
                        BookDocumentItemAlignment.END -> Alignment.BottomStart
                    },
                ) {
                    BookDocumentRichTextRenderer(
                        value = cell.content,
                        identity = "$selectionIdentity:cell:$rowIndex:$cellIndex",
                        block = remember(block, cell) { block.forTableCell(cell) },
                        onAnchorClick = onAnchorClick,
                        onExternalLinkClick = onExternalLinkClick,
                        separatorAfter = when {
                            cellIndex < row.cells.lastIndex -> "\t"
                            rowIndex < content.rows.lastIndex -> "\n"
                            else -> "\n\n"
                        },
                    )
                }
            }
        }
    }
}
