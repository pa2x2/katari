package app.katari.entry.interactions.book.document.reader.box

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBorder
import app.katari.entry.interactions.book.document.model.BookDocumentBoxMeaning
import app.katari.entry.interactions.book.document.model.BookDocumentBoxStyle
import app.katari.entry.interactions.book.document.model.BookDocumentTextDirection
import app.katari.presentation.kit.theme.KatariTheme
import kotlin.math.roundToInt

/*
 * The room boxes take, shared by the composed rows and the off-screen page measurer so a page break lands where the
 * drawn page ends. [emDp] is the reader's em: the base text size times the user's text scale.
 */

internal data class BookDocumentBoxEdges(val left: Dp, val top: Dp, val right: Dp, val bottom: Dp)

/**
 * Margins outside the slice's border, in a row with [available] room; an open edge has none. Without a width to take
 * them from, margins given as a fraction are what [BookDocumentBoxStyle.marginEm] keeps for them.
 */
internal fun BookDocumentBoxSlice.margins(
    emDp: Float,
    available: Dp = 0.dp,
): BookDocumentBoxEdges = with(style.marginEm) {
    BookDocumentBoxEdges(
        left = maxOf((left * emDp).dp, available * style.leftMarginFraction),
        top = (topMarginEm * emDp).dp,
        right = maxOf((right * emDp).dp, available * style.rightMarginFraction),
        bottom = (bottomMarginEm * emDp).dp,
    )
}

/** Border widths plus padding inside them, and the reader's own quotation rule; an open edge has neither. */
internal fun BookDocumentBoxSlice.frame(emDp: Float): BookDocumentBoxEdges = with(style) {
    BookDocumentBoxEdges(
        left = borders.left.width() + (paddingEm.left * emDp).dp +
            if (hasQuoteRule) KatariTheme.spacing.m else 0.dp,
        top = if (opens) borders.top.width() + (paddingEm.top * emDp).dp else 0.dp,
        right = borders.right.width() + (paddingEm.right * emDp).dp,
        bottom = if (closes) borders.bottom.width() + (paddingEm.bottom * emDp).dp else 0.dp,
    )
}

/** Whether the reader marks the box as a quotation with a rule beside it, as the book draws nothing around it. */
internal val BookDocumentBoxStyle.hasQuoteRule: Boolean
    get() = meaning == BookDocumentBoxMeaning.QUOTE && !decorated

/** Width of the box, border included, within [availablePx]. */
internal fun BookDocumentBoxStyle.widthPx(availablePx: Int, emPx: Float): Int {
    var width = availablePx
    widthFraction?.let { fraction -> width = minOf(width, (availablePx * fraction).roundToInt()) }
    maxWidthEm?.let { maxWidth -> width = minOf(width, (maxWidth * emPx).roundToInt()) }
    return width.coerceAtLeast(0)
}

/** Width left for a block's content inside [slices], outermost first. */
internal fun Density.boxedContentWidthPx(slices: List<BookDocumentBoxSlice>, availablePx: Int, emDp: Float): Int =
    slices.fold(availablePx) { available, slice ->
        val margins = slice.margins(emDp, available.toDp())
        val frame = slice.frame(emDp)
        val box = slice.style.widthPx(available - margins.left.roundToPx() - margins.right.roundToPx(), emDp.dp.toPx())
        (box - frame.left.roundToPx() - frame.right.roundToPx()).coerceAtLeast(0)
    }

/**
 * How far the first line of [block] can be pulled back into the room its boxes leave beside it, in em. Margins given
 * as a fraction count with the least they take, so text drawn and measured agree without knowing the row's width.
 */
internal fun List<BookDocumentBoxSlice>.hangingRoomEm(block: BookDocumentBlock): Float {
    val rightToLeft = block.style.direction == BookDocumentTextDirection.RIGHT_TO_LEFT
    return sumOf { slice ->
        val (margin, padding) = slice.style.marginEm to slice.style.paddingEm
        (if (rightToLeft) margin.right + padding.right else margin.left + padding.left).toDouble()
    }.toFloat()
}

/** Height [slices] add above and below a block's content. */
internal fun Density.boxedVerticalPx(slices: List<BookDocumentBoxSlice>, emDp: Float): Int = slices.sumOf { slice ->
    val margins = slice.margins(emDp)
    val frame = slice.frame(emDp)
    margins.top.roundToPx() + margins.bottom.roundToPx() + frame.top.roundToPx() + frame.bottom.roundToPx()
}

private fun BookDocumentBorder?.width(): Dp = this?.widthDp?.dp ?: 0.dp
