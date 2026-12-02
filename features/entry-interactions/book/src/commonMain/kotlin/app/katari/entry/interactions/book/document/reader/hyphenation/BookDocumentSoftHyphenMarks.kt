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
 * Draws a hyphen after each line of the text [layout] gives that breaks at a soft hyphen, for text layout that breaks
 * there without showing one. The hyphen hangs past the line's end, which keeps the width the line was broken to.
 */
internal fun Modifier.softHyphenMarks(measurer: TextMeasurer, layout: () -> TextLayoutResult?): Modifier =
    drawWithCache {
        val marks = layout()?.softHyphenMarks(measurer).orEmpty()
        onDrawWithContent {
            drawContent()
            marks.forEach { (topLeft, hyphen) -> drawText(hyphen, topLeft = topLeft) }
        }
    }

private fun TextLayoutResult.softHyphenMarks(measurer: TextMeasurer): List<Pair<Offset, TextLayoutResult>> {
    val text = layoutInput.text
    // The last line ends the text, never at a soft hyphen it breaks at
    return (0 until lineCount - 1).mapNotNull { line ->
        val end = getLineEnd(line)
        if (end < 1 || text[end - 1] != SOFT_HYPHEN) return@mapNotNull null
        // The hyphen takes the style of the soft hyphen it stands for, such as the italics of the word it splits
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

internal const val SOFT_HYPHEN = '­'
private const val HYPHEN = "-"
