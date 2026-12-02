package app.katari.entry.interactions.book.document.reader.table

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.model.layoutBookDocumentTable
import app.katari.entry.interactions.book.document.reader.BookDocumentRichTextRenderer
import app.katari.entry.interactions.book.document.reader.theme.LocalBookDocumentReaderPalette
import app.katari.presentation.kit.theme.KatariTheme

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
    val grid = remember(content.rows) { requireNotNull(content.rows.layoutBookDocumentTable()) }
    Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
        content.caption?.let {
            BookDocumentRichTextRenderer(
                value = it,
                identity = "$selectionIdentity:table-caption",
                block = block,
                onAnchorClick = onAnchorClick,
                onExternalLinkClick = onExternalLinkClick,
                separatorAfter = "\n",
            )
        }
        val cells = remember(content.rows) {
            content.rows.flatMapIndexed { rowIndex, row -> row.cells.indices.map { rowIndex to it } }
        }
        BookDocumentTableGrid(grid, block, viewportWidth, Modifier.background(palette.fill)) { index ->
            val (rowIndex, cellIndex) = cells[index]
            val row = content.rows[rowIndex]
            val cell = row.cells[cellIndex]
            BookDocumentRichTextRenderer(
                value = cell.content,
                identity = "$selectionIdentity:cell:$rowIndex:$cellIndex",
                block = block.forTableCell(cell),
                onAnchorClick = onAnchorClick,
                onExternalLinkClick = onExternalLinkClick,
                separatorAfter = when {
                    cellIndex < row.cells.lastIndex -> "\t"
                    rowIndex < content.rows.lastIndex -> "\n"
                    else -> "\n\n"
                },
                modifier = Modifier.padding(KatariTheme.spacing.s),
            )
        }
    }
}
