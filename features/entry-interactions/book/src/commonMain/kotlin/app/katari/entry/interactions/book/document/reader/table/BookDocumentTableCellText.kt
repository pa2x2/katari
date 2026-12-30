package app.katari.entry.interactions.book.document.reader.table

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentTableCell
import app.katari.entry.interactions.book.document.reader.BOOK_DOCUMENT_BASE_TEXT_SIZE_SP
import app.katari.entry.interactions.book.document.reader.BookDocumentTypography
import app.katari.entry.interactions.book.document.reader.bookDocumentFontSize
import app.katari.entry.interactions.book.document.reader.bookDocumentTextPresentation
import app.katari.entry.interactions.book.document.reader.bookDocumentTextStyle
import app.katari.entry.interactions.book.document.reader.softHyphens
import app.katari.entry.interactions.book.document.reader.toSelectableAnnotatedString
import app.katari.entry.interactions.book.document.reader.wordSpace

internal data class BookDocumentTableCellText(val text: AnnotatedString, val style: TextStyle)

/** The text of [cell] in [block], a table, as it is drawn. */
internal fun bookDocumentTableCellText(
    cell: BookDocumentTableCell,
    block: BookDocumentBlock,
    fonts: Map<String, FontFamily>,
    typography: BookDocumentTypography,
): BookDocumentTableCellText {
    val cellBlock = block.forTableCell(cell)
    val fontSize = bookDocumentFontSize(cellBlock, typography.textScale, BOOK_DOCUMENT_BASE_TEXT_SIZE_SP)
    val text = cell.content.text.trimEnd('\n')
    val presentation = bookDocumentTextPresentation(
        text,
        cell.content.inlineStyles,
        cellBlock.style.textTransform,
        typography.wordSpace(cellBlock),
        typography.softHyphens(cellBlock, text),
        typography.readings,
    )
    return BookDocumentTableCellText(
        text = presentation.toSelectableAnnotatedString(
            fonts = fonts,
            links = emptyList(),
            inlineStyles = cell.content.inlineStyles,
            token = "",
            baseFontSize = fontSize.value,
            typography = typography,
            linkColor = Color.Unspecified,
            onLinkClick = {},
        ),
        style = bookDocumentTextStyle(cellBlock, fontSize, fonts, typography),
    )
}
