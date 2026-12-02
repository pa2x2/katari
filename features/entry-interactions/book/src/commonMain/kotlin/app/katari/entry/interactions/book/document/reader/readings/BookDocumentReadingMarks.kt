package app.katari.entry.interactions.book.document.reader.readings

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.isSpecified
import app.katari.entry.interactions.book.document.model.BookDocumentInlineStyleRange
import app.katari.entry.interactions.book.document.reader.BOOK_DOCUMENT_MARK_SCALE
import app.katari.entry.interactions.book.document.reader.BookDocumentTextPresentation
import app.katari.entry.interactions.book.document.reader.vertical.BookDocumentUprightGlyphs
import app.katari.entry.interactions.book.document.reader.vertical.EM_BOX_BOTTOM
import app.katari.entry.interactions.book.document.reader.vertical.EM_BOX_TOP
import app.katari.entry.interactions.book.document.reader.vertical.blanksUpright
import app.katari.entry.interactions.book.document.reader.vertical.drawUpright

/**
 * Draws over the text [layout] gives the readings (ruby) and emphasis marks [styles] carry, at half the size of the
 * text under them: a reading centred over its base, spread across it when shorter, and split over the lines its base
 * breaks across; a mark over each character that isn't a space or punctuation. [readings] says whether readings show;
 * emphasis marks always do. The room they take above each line comes from the chapter's line height
 * (`BookDocumentTypography.markRoom`), so drawing them moves no text.
 */
internal fun Modifier.readingMarks(
    measurer: TextMeasurer,
    presentation: BookDocumentTextPresentation,
    styles: List<BookDocumentInlineStyleRange>,
    readings: Boolean,
    upright: BookDocumentUprightGlyphs?,
    layout: () -> TextLayoutResult?,
): Modifier = drawWithCache {
    val marks = layout()?.readingMarks(measurer, presentation, styles, readings, upright).orEmpty()
    // In vertical text a reading's kana stand upright in the column beside their base, as the text's own do
    val glyphs = upright?.let { marks.flatMap { (topLeft, mark) -> it.placed(mark, topLeft) } }.orEmpty()
    onDrawWithContent {
        drawContent()
        marks.forEach { (topLeft, mark) -> drawText(mark, topLeft = topLeft) }
        drawUpright(glyphs)
    }
}

/** Whether [styles] has anything [readingMarks] draws. */
internal fun hasReadingMarks(styles: List<BookDocumentInlineStyleRange>, readings: Boolean): Boolean =
    styles.any { it.style.emphasisMark != null || (readings && it.style.reading != null) }

private fun TextLayoutResult.readingMarks(
    measurer: TextMeasurer,
    presentation: BookDocumentTextPresentation,
    styles: List<BookDocumentInlineStyleRange>,
    readings: Boolean,
    upright: BookDocumentUprightGlyphs?,
): List<Pair<Offset, TextLayoutResult>> = buildList {
    val length = layoutInput.text.length
    styles.forEach { range ->
        val start = presentation.start(range.start).coerceAtMost(length)
        val end = presentation.end(range.endExclusive).coerceAtMost(length)
        if (end <= start) return@forEach
        val reading = range.style.reading?.takeIf { readings }
        val emphasis = range.style.emphasisMark
        if (reading != null) {
            for (line in getLineForOffset(start)..getLineForOffset(end - 1)) {
                val lineStart = maxOf(start, getLineStart(line))
                val lineEnd = minOf(end, getLineEnd(line, visibleEnd = true))
                val base = baseBounds(presentation, lineStart, lineEnd) ?: continue
                val share = range.clipped(presentation.source(lineStart), presentation.source(lineEnd))
                    ?.style?.reading ?: continue
                add(markOver(measurer, share, base, line, lineStart, upright))
            }
        } else if (emphasis != null) {
            for (offset in start until end) {
                val character = layoutInput.text[offset]
                if (offset in presentation.insertedOffsets || !character.takesEmphasis()) continue
                add(markOver(measurer, emphasis, getBoundingBox(offset), getLineForOffset(offset), offset, upright))
            }
        }
    }
}

// Where the characters of start until end sit, leaving out what the reader adds between them, such as soft hyphens
private fun TextLayoutResult.baseBounds(presentation: BookDocumentTextPresentation, start: Int, end: Int): Rect? {
    val shown = (start until end).filter { it !in presentation.insertedOffsets && !layoutInput.text[it].isWhitespace() }
    if (shown.isEmpty()) return null
    val first = getBoundingBox(shown.first())
    val last = getBoundingBox(shown.last())
    return Rect(minOf(first.left, last.left), first.top, maxOf(first.right, last.right), first.bottom)
}

/**
 * [mark] laid out at half the size of the text at [offset], in its colour and face, centred over [base] on [line] and
 * spread across it when narrower, so a reading of several characters lines up with the characters it reads.
 */
private fun TextLayoutResult.markOver(
    measurer: TextMeasurer,
    mark: String,
    base: Rect,
    line: Int,
    offset: Int,
    upright: BookDocumentUprightGlyphs?,
): Pair<Offset, TextLayoutResult> {
    val text = layoutInput.text
    val own = text.subSequence(offset, offset + 1).spanStyles.filterNot { it.blanksUpright() }
        .fold(null as SpanStyle?) { merged, span -> merged?.merge(span.item) ?: span.item }
    val baseSize = own?.fontSize?.takeIf(TextUnit::isSpecified) ?: layoutInput.style.fontSize
    val style = (own?.let(layoutInput.style::merge) ?: layoutInput.style).copy(
        fontSize = baseSize * BOOK_DOCUMENT_MARK_SCALE,
        lineHeight = TextUnit.Unspecified,
        letterSpacing = TextUnit.Unspecified,
        textIndent = TextIndent.None,
        textAlign = TextAlign.Start,
        textDecoration = TextDecoration.None,
        background = Color.Unspecified,
        baselineShift = null,
    )
    fun measure(letterSpacing: TextUnit): TextLayoutResult {
        val spaced = style.copy(letterSpacing = letterSpacing)
        return measurer.measure(
            text = AnnotatedString(mark).let { upright?.hiding(it, spaced) ?: it },
            style = spaced,
            softWrap = false,
            density = layoutInput.density,
            layoutDirection = layoutInput.layoutDirection,
            fontFamilyResolver = layoutInput.fontFamilyResolver,
        )
    }
    var laidOut = measure(TextUnit.Unspecified)
    val spare = base.width - laidOut.size.width
    val characters = mark.codePointCount(0, mark.length)
    if (characters > 1 && spare > 0) {
        val markSizePx = with(layoutInput.density) { style.fontSize.toPx() }
        laidOut = measure((spare / characters / markSizePx).em)
    }
    val baseSizePx = with(layoutInput.density) { baseSize.toPx() }
    // The mark sits just above the em box of the text under it, and its own em box reaches below its baseline
    val bottom = getLineBaseline(line) - baseSizePx * (EM_BOX_TOP + MARK_GAP)
    val markBaseline = bottom - baseSizePx * BOOK_DOCUMENT_MARK_SCALE * EM_BOX_BOTTOM
    val left = base.center.x - laidOut.size.width / 2f
    return Offset(left, markBaseline - laidOut.firstBaseline) to laidOut
}

// CSS leaves spaces and punctuation without an emphasis mark
private fun Char.takesEmphasis(): Boolean = !isWhitespace() && when (category) {
    CharCategory.CONNECTOR_PUNCTUATION,
    CharCategory.DASH_PUNCTUATION,
    CharCategory.START_PUNCTUATION,
    CharCategory.END_PUNCTUATION,
    CharCategory.INITIAL_QUOTE_PUNCTUATION,
    CharCategory.FINAL_QUOTE_PUNCTUATION,
    CharCategory.OTHER_PUNCTUATION,
    -> false
    else -> true
}

private const val MARK_GAP = 0.04f
