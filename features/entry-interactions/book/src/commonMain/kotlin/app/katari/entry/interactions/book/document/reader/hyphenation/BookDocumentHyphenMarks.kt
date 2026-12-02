package app.katari.entry.interactions.book.document.reader.hyphenation

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextIndent

/**
 * Draws a hyphen after each line of the text [layout] gives that breaks a word without the layout showing one: a line
 * that breaks at a soft hyphen where the layout shows none, and the last line when [endsInsideWord] says the text ends
 * inside a word that goes on elsewhere, on the next page or below a float, which no layout hyphenates at the text's
 * end. The hyphen hangs past the line's end, which keeps the width the line was broken to.
 */
internal fun Modifier.hyphenMarks(
    measurer: TextMeasurer,
    endsInsideWord: Boolean,
    layout: () -> TextLayoutResult?,
): Modifier = drawWithCache {
    val marks = layout()?.hyphenMarks(measurer, endsInsideWord).orEmpty()
    onDrawWithContent {
        drawContent()
        marks.forEach { (topLeft, hyphen) -> drawText(hyphen, topLeft = topLeft) }
    }
}

private fun TextLayoutResult.hyphenMarks(
    measurer: TextMeasurer,
    endsInsideWord: Boolean,
): List<Pair<Offset, TextLayoutResult>> {
    val text = layoutInput.text
    // The last line ends the text, never at a soft hyphen it breaks at
    val atSoftHyphens = if (LAYOUT_SHOWS_SOFT_HYPHENS) {
        emptyList()
    } else {
        (0 until lineCount - 1).filter { line -> getLineEnd(line).let { it > 0 && text[it - 1] == SOFT_HYPHEN } }
    }
    val lines = if (endsInsideWord && text.isNotEmpty()) atSoftHyphens + (lineCount - 1) else atSoftHyphens
    return lines.map { line ->
        val end = getLineEnd(line)
        // The hyphen takes the style of what it follows, such as the italics of the word it splits
        val styled = text.subSequence(end - 1, end)
        val hyphen = measurer.measure(
            text = AnnotatedString(HYPHEN, styled.spanStyles),
            style = layoutInput.style.copy(textIndent = TextIndent.None),
            density = layoutInput.density,
            layoutDirection = layoutInput.layoutDirection,
            fontFamilyResolver = layoutInput.fontFamilyResolver,
        )
        val left = if (getParagraphDirection(end - 1) == ResolvedTextDirection.Rtl) {
            getLineLeft(line) - hyphen.size.width
        } else {
            getLineRight(line)
        }
        Offset(left, getLineBaseline(line) - hyphen.firstBaseline) to hyphen
    }
}

internal const val SOFT_HYPHEN = '\u00AD'
private const val HYPHEN = "-"
