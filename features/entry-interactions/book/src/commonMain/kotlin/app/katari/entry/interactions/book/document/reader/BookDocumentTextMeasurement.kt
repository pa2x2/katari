package app.katari.entry.interactions.book.document.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Constraints
import app.katari.entry.interactions.book.document.model.BookDocumentBlock

/** A text block laid out off-screen the way [BookDocumentSelectableText] draws it, for page breaks and float splits. */
internal class BookDocumentMeasuredText(
    val layout: TextLayoutResult,
    private val presentation: BookDocumentTextPresentation,
) {
    /** Offset in the block's text where [line] ends, without display-only characters. */
    fun sourceLineEnd(line: Int): Int {
        val end = layout.getLineEnd(line)
        return end - presentation.insertedOffsets.count { it < end }
    }

    /** Offset in the block's text where [line] starts. */
    fun sourceLineStart(line: Int): Int {
        val start = layout.getLineStart(line)
        return start - presentation.insertedOffsets.count { it < start }
    }
}

internal fun TextMeasurer.measureBookDocumentText(
    block: BookDocumentBlock,
    blockText: String,
    fonts: Map<String, FontFamily>,
    typography: BookDocumentTypography,
    width: Int,
    continuesParagraph: Boolean = false,
): BookDocumentMeasuredText {
    // The drawn text leaves out the paragraph's terminal line breaks
    val visibleText = blockText.trimEnd('\n')
    val presentation = bookDocumentTextPresentation(
        visibleText,
        block.inlineStyles,
        block.style.textTransform,
        typography.wordSpace(block),
        typography.softHyphens(block, visibleText),
    )
    val fontSize = bookDocumentFontSize(block, typography.textScale, BOOK_DOCUMENT_BASE_TEXT_SIZE_SP)
    val annotated = presentation.toSelectableAnnotatedString(
        fonts,
        block.links,
        block.inlineStyles,
        "",
        fontSize.value,
        Color.Unspecified,
        {},
    )
    val layout = measure(
        text = annotated,
        style = bookDocumentTextStyle(block, fontSize, fonts, typography, continuesParagraph = continuesParagraph),
        constraints = Constraints(maxWidth = width.coerceAtLeast(0)),
    )
    return BookDocumentMeasuredText(layout, presentation)
}
