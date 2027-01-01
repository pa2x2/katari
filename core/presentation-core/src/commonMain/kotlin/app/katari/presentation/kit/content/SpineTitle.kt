package app.katari.presentation.kit.content

import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.inTitleFonts
import app.katari.presentation.kit.theme.style
import java.text.BreakIterator

/**
 * [title] down the back of a book, from its top: turned on its side, or in Chinese, Japanese and Korean with each letter
 * upright under the last. It takes as many lines as fit side by side and is cut after them, which [onCut] is told. A
 * word a little longer than the spine makes the title smaller rather than break. It says nothing to screen readers.
 */
@Composable
internal fun SpineTitle(
    title: String,
    color: Color,
    shadowed: Boolean,
    onCut: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val family = TextRole.SectionTitle.style(MaterialTheme.typography).fontFamily
    val style = remember(family, shadowed) {
        TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            lineHeight = LINE_HEIGHT.em,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            shadow = if (shadowed) LetterShadow else null,
        )
    }
    val trimmed = title.trim()
    val text = inTitleFonts(trimmed)
    val upright = remember(trimmed) { trimmed.standsUpright() }
    Spacer(
        modifier.drawWithCache {
            val line = (style.fontSize * LINE_HEIGHT).toPx()
            val lines = (size.width / line).toInt().coerceAtLeast(1)
            if (upright) {
                val columns = measurer.columns(trimmed, style, size, line, lines)
                onCut(columns.last().text.layoutInput.text.endsWith(DOTS_DOWNWARD))
                onDrawBehind { drawColumns(columns, line, color) }
            } else {
                val sideways = style.copy(textDirection = TextDirection.Content, lineBreak = LineBreak.Heading)
                val longestWord = measurer.measure(text, sideways).multiParagraph.minIntrinsicWidth
                // A word that breaks at the smallest size too is left at full size
                val share = (size.height / longestWord).takeIf { it in SMALLEST_SHARE..1f } ?: 1f
                val layout = measurer.measure(
                    text = text,
                    style = sideways.copy(fontSize = sideways.fontSize * share),
                    overflow = TextOverflow.Ellipsis,
                    maxLines = lines,
                    constraints = Constraints(maxWidth = size.height.toInt().coerceAtLeast(0)),
                )
                onCut(layout.hasVisualOverflow)
                onDrawBehind { drawOnItsSide(layout, color) }
            }
        },
    )
}

/** Turned so that the title starts at the top of the book whichever way it is written. */
private fun DrawScope.drawOnItsSide(layout: TextLayoutResult, color: Color) {
    val width = layout.size.width.toFloat()
    val height = layout.size.height.toFloat()
    if (layout.getParagraphDirection(0) == ResolvedTextDirection.Rtl) {
        translate(left = (size.width - height) / 2, top = width) {
            rotate(-90f, pivot = Offset.Zero) { drawText(layout, color) }
        }
    } else {
        translate(left = (size.width + height) / 2) {
            rotate(90f, pivot = Offset.Zero) { drawText(layout, color) }
        }
    }
}

/** A column of letters, and by their place in it those that [text] leaves out, as they are drawn another way. */
private class LetterColumn(val text: TextLayoutResult, val others: Map<Int, TextLayoutResult>)

/** The first column goes on the right. */
private fun DrawScope.drawColumns(columns: List<LetterColumn>, line: Float, color: Color) {
    val left = (size.width - columns.size * line) / 2
    columns.asReversed().forEachIndexed { index, column ->
        val middle = left + (index + 0.5f) * line
        drawText(column.text, color, Offset(middle - column.text.size.width / 2f, 0f))
        column.others.forEach { (place, letter) -> drawTurned(letter, Offset(middle, (place + 0.5f) * line), color) }
    }
}

/** A bracket or a dash is turned with the line, and a comma or a full stop goes to the other corner of its square. */
private fun DrawScope.drawTurned(letter: TextLayoutResult, center: Offset, color: Color) {
    val corner = center - Offset(letter.size.width / 2f, letter.size.height / 2f)
    if (letter.layoutInput.text.text in STOPS) {
        val shift = letter.size.width * STOP_SHIFT
        drawText(letter, color, corner + Offset(shift, -shift))
    } else {
        rotate(90f, pivot = center) { drawText(letter, color, corner) }
    }
}

private fun TextMeasurer.columns(
    title: String,
    style: TextStyle,
    room: Size,
    line: Float,
    lines: Int,
): List<LetterColumn> {
    val perColumn = (room.height / line).toInt().coerceAtLeast(1)
    val letters = title.letters()
    val shown = if (letters.size <= perColumn * lines) letters else letters.take(perColumn * lines - 1) + DOTS_DOWNWARD
    val columnStyle = style.copy(textAlign = TextAlign.Center)
    return shown.chunked(perColumn).map { column ->
        LetterColumn(
            text = measure(column.joinToString("\n") { if (it.isDrawnAnotherWay()) " " else it }, columnStyle),
            others = column.withIndex()
                .filter { (_, letter) -> letter.isDrawnAnotherWay() }
                .associate { (place, letter) -> place to measure(letter, columnStyle) },
        )
    }
}

private fun String.isDrawnAnotherWay(): Boolean = this in TURNED || this in STOPS

/** What a reader sees as letters, each with the marks written on it. */
private fun String.letters(): List<String> {
    val breaks = BreakIterator.getCharacterInstance().also { it.setText(this) }
    return generateSequence(breaks.next()) { breaks.next() }
        .takeWhile { it != BreakIterator.DONE }
        .fold(0 to emptyList<String>()) { (start, letters), end -> end to letters + substring(start, end) }
        .second
}

/** Whether most of its letters are of a script that is also written downward. */
private fun String.standsUpright(): Boolean {
    val letters = filter(Char::isLetter)
    return letters.isNotEmpty() && letters.count { it.isWrittenDownward() } * 2 >= letters.length
}

private fun Char.isWrittenDownward(): Boolean = when (Character.UnicodeScript.of(code)) {
    Character.UnicodeScript.HAN,
    Character.UnicodeScript.HIRAGANA,
    Character.UnicodeScript.KATAKANA,
    Character.UnicodeScript.HANGUL,
    Character.UnicodeScript.BOPOMOFO,
    -> true
    // The bar that lengthens a vowel, which belongs to no one script
    else -> this == 'ー'
}

private val LetterShadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 1f), blurRadius = 3f)

private const val LINE_HEIGHT = 1.12f
private const val SMALLEST_SHARE = 0.8f

private const val TURNED = "ー〜～…‥—–-「」『』（）()【】［］[]〈〉《》〔〕：:"
private const val STOPS = "、。，．"
private const val STOP_SHIFT = 0.6f
private const val DOTS_DOWNWARD = "\u22EE"
