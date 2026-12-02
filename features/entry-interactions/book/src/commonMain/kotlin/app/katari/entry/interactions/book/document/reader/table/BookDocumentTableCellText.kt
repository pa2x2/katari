package app.katari.entry.interactions.book.document.reader.table

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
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

internal data class BookDocumentTableCellText(
    val text: AnnotatedString,
    val style: TextStyle,
    val bottomSpacing: Int,
)

internal fun bookDocumentTableTexts(
    cells: List<BookDocumentTableCell>,
    block: BookDocumentBlock,
    fonts: Map<String, FontFamily>,
    textScale: Float,
    density: Density,
): List<BookDocumentTableCellText> =
    cells.map { cell ->
        val cellBlock = block.forTableCell(cell)
        val fontSize = bookDocumentFontSize(cellBlock, textScale, BOOK_DOCUMENT_BASE_TEXT_SIZE_SP)
        // Table cells keep the book's own layout and whole words, which their column widths are measured for.
        val typography = BookDocumentTypography(textScale = textScale, hyphenation = false)
        val text = cell.content.text.trimEnd('\n')
        val terminalBreaks = cell.content.text.length - text.length
        BookDocumentTableCellText(
            text = bookDocumentTextPresentation(
                text,
                cell.content.inlineStyles,
                cellBlock.style.textTransform,
                typography.wordSpace(cellBlock),
                typography.softHyphens(cellBlock, text),
                // Table cells draw no marks over their text
                readings = false,
            ).toSelectableAnnotatedString(
                fonts = fonts,
                links = emptyList(),
                inlineStyles = cell.content.inlineStyles,
                token = "",
                baseFontSize = fontSize.value,
                linkColor = Color.Unspecified,
                onLinkClick = {},
            ),
            style = bookDocumentTextStyle(cellBlock, fontSize, fonts, typography),
            bottomSpacing = with(density) {
                ((terminalBreaks - 1).coerceAtLeast(0) * 20 * textScale).dp.roundToPx()
            },
        )
    }
