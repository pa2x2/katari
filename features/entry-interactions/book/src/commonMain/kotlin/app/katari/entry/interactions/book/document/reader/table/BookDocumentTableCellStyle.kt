package app.katari.entry.interactions.book.document.reader.table

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentTableCell
import app.katari.entry.interactions.book.document.reader.BOOK_DOCUMENT_BASE_TEXT_SIZE_SP
import app.katari.entry.interactions.book.document.reader.BookDocumentTypography
import app.katari.entry.interactions.book.document.reader.box.BookDocumentBoxEdges
import app.katari.entry.interactions.book.document.reader.box.BookDocumentBoxSlice
import app.katari.entry.interactions.book.document.reader.box.frame
import app.katari.presentation.kit.theme.KatariTheme

/*
 * What a table's cells look like, shared by the drawn cells and the off-screen measurement of their rows and columns.
 */

/** [this] table's block as the paragraph [cell] sets its text in. */
internal fun BookDocumentBlock.forTableCell(cell: BookDocumentTableCell): BookDocumentBlock = copy(style = cell.style)

/**
 * The reader's typography in a table: its font, weight and size. The rest stays the book's, and words stay whole, which
 * the column widths are measured for. Cells have no room for marks over their text.
 */
internal fun BookDocumentTypography.forTables(): BookDocumentTypography =
    BookDocumentTypography(
        textScale = textScale,
        textWeight = textWeight,
        font = font,
        hyphenation = false,
        readings = false,
    )

/** Whether the table is drawn as the book has it, instead of on the reader's own panel, as with its styles off. */
internal fun BookDocumentBlockContent.Table.drawnAsBook(publisherStyles: Boolean): Boolean =
    drawnByBook && publisherStyles

/** Border and padding of [cell]. On the reader's panel the cells keep at least its own padding. */
internal fun BookDocumentBlockContent.Table.cellFrame(
    cell: BookDocumentTableCell,
    publisherStyles: Boolean,
    textScale: Float,
): BookDocumentBoxEdges {
    val frame = BookDocumentBoxSlice(cell.box, opens = true, closes = true)
        .frame(BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * textScale)
    if (drawnAsBook(publisherStyles)) return frame
    val padding = KatariTheme.spacing.s
    if (!publisherStyles) return BookDocumentBoxEdges(padding, padding, padding, padding)
    fun side(own: Dp) = maxOf(own, padding)
    return BookDocumentBoxEdges(side(frame.left), side(frame.top), side(frame.right), side(frame.bottom))
}

internal fun BookDocumentBoxEdges.toPx(density: Density): IntRect = with(density) {
    IntRect(left.roundToPx(), top.roundToPx(), right.roundToPx(), bottom.roundToPx())
}
