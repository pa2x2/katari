package app.katari.entry.interactions.book.document.reader.box

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.entry.interactions.book.document.model.BookDocumentBoxMeaning
import app.katari.entry.interactions.book.document.model.BookDocumentBoxStyle
import app.katari.entry.interactions.book.document.model.BookDocumentInsets
import app.katari.entry.interactions.book.document.reader.BOOK_DOCUMENT_BASE_TEXT_SIZE_SP
import app.katari.entry.interactions.book.document.reader.BookDocumentTypography

/** The space kept above and below a block, inside the boxes around it, in em of the reader's base text size. */
@Immutable
internal data class BookDocumentBlockSpacing(val topEm: Float, val bottomEm: Float) {
    fun top(textScale: Float): Dp = (topEm * BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * textScale).dp

    fun bottom(textScale: Float): Dp = (bottomEm * BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * textScale).dp
}

/** Where a block stands: its share of the boxes around it, outermost first, and the space it keeps inside them. */
@Immutable
internal data class BookDocumentBlockPlacement(
    val slices: List<BookDocumentBoxSlice>,
    val spacing: BookDocumentBlockSpacing,
)

/**
 * Places the block at [index], for whatever draws or measures it.
 *
 * Neighbouring margins overlap as a browser's do. The margins that meet at an edge, of the block and of the boxes that
 * open or close at it, become one gap as wide as the widest of them, which lies outside the outermost of those boxes; a
 * border or padding between two margins keeps them apart. The same goes for the gap between two blocks: the first keeps
 * its bottom margin, and the second only what its top margin adds to it. A floated block's own margins overlap nothing.
 *
 * With the book's styles off, by [styled], boxes keep only that space, and lists the room for their markers.
 *
 * @param rowStart the first block of the row, where the block shares it with a float before it.
 * @param startsBlock false for the rest of a block begun on another page, which opens no box.
 * @param endsBlock false for a block that goes on on another page, which closes no box.
 * @param cutAbove drops the gap above, at a page's top edge.
 * @param cutBelow the same at its bottom edge.
 */
internal fun BookDocumentTypography.placement(
    boxes: BookDocumentBoxIndex,
    index: Int,
    styled: Boolean,
    rowStart: Int = index,
    startsBlock: Boolean = true,
    endsBlock: Boolean = true,
    cutAbove: Boolean = false,
    cutBelow: Boolean = false,
): BookDocumentBlockPlacement {
    val around = boxes.boxesAround(index)
    val above = if (startsBlock) marginsAbove(boxes, index, styled, rowStart) else MarginsAtEdge.None
    val below = if (endsBlock) marginsBelow(boxes, index, styled) else MarginsAtEdge.None
    val gapAbove = if (cutAbove) {
        0f
    } else {
        (above.outer - marginsBelow(boxes, rowStart - 1, styled).outer).coerceAtLeast(0f)
    }
    val topMargins = above.withOuter(gapAbove)
    val bottomMargins = if (cutBelow) below.withOuter(0f) else below.kept
    val slices = around.mapIndexed { position, box ->
        val fromInside = around.lastIndex - position
        val opens = startsBlock && box.firstBlockIndex in rowStart..index
        val closes = endsBlock && box.lastBlockIndex == index
        BookDocumentBoxSlice(
            style = if (styled) box.style else box.style.withoutLooks(),
            opens = opens,
            closes = closes,
            topMarginEm = if (opens) topMargins[fromInside + 1] else 0f,
            bottomMarginEm = if (closes) bottomMargins[fromInside + 1] else 0f,
        )
    }
    return BookDocumentBlockPlacement(slices, BookDocumentBlockSpacing(topMargins.first(), bottomMargins.first()))
}

private fun BookDocumentTypography.marginsAbove(
    boxes: BookDocumentBoxIndex,
    index: Int,
    styled: Boolean,
    rowStart: Int,
): MarginsAtEdge {
    val opening = boxes.boxesAround(index).filter { it.firstBlockIndex >= rowStart }.asReversed()
    return overlapping(
        block = spacingBeforeEm(boxes.blocks[index]),
        boxes = opening.map { Margin(it.style.marginEm.top, keepsInside = styled && it.style.framedAbove) },
        apartAfter = boxes.floatBoxCount(index),
    )
}

/** [index] can be one before the first block, where there is nothing to overlap with. */
private fun BookDocumentTypography.marginsBelow(
    boxes: BookDocumentBoxIndex,
    index: Int,
    styled: Boolean,
): MarginsAtEdge {
    val block = boxes.blocks.getOrNull(index) ?: return MarginsAtEdge.None
    val closing = boxes.boxesAround(index).filter { it.lastBlockIndex == index }.asReversed()
    return overlapping(
        block = spacingAfterEm(block),
        boxes = closing.map { Margin(it.style.marginEm.bottom, keepsInside = styled && it.style.framedBelow) },
        apartAfter = boxes.floatBoxCount(index),
    )
}

/** How many boxes go with the block at [index] where it is floated; null where it isn't. */
private fun BookDocumentBoxIndex.floatBoxCount(index: Int): Int? =
    if (blocks[index].style.flow.float != null) ownBoxCount(index) else null

/** @property keepsInside whether what is inside the box keeps its margin there, apart from the box's own. */
private class Margin(val em: Float, val keepsInside: Boolean)

/**
 * What is left of the margins at one edge of a block once they overlap.
 *
 * @property kept the margin of the block, followed by those of the boxes that open or close there, innermost first.
 * @property outer the margin that lies outside all of them, which overlaps with the neighbouring block's; it is the last
 * of [kept], unless the block is floated.
 */
private class MarginsAtEdge(val kept: List<Float>, val outer: Float, private val outerIndex: Int?) {
    fun withOuter(em: Float): List<Float> =
        if (outerIndex == null) kept else kept.mapIndexed { index, margin -> if (index == outerIndex) em else margin }

    companion object {
        val None = MarginsAtEdge(kept = listOf(0f), outer = 0f, outerIndex = null)
    }
}

/** Overlaps the margins of [block] and of [boxes], innermost first, but none across the box number [apartAfter]. */
private fun overlapping(block: Float, boxes: List<Margin>, apartAfter: Int?): MarginsAtEdge {
    val kept = MutableList(boxes.size + 1) { 0f }
    var widest = block
    boxes.forEachIndexed { index, box ->
        if (box.keepsInside || index == apartAfter) {
            kept[index] = widest
            widest = 0f
        }
        widest = maxOf(widest, box.em)
    }
    kept[kept.lastIndex] = widest
    return if (apartAfter != null && apartAfter >= boxes.size) {
        MarginsAtEdge(kept, outer = 0f, outerIndex = null)
    } else {
        MarginsAtEdge(kept, outer = widest, outerIndex = kept.lastIndex)
    }
}

private fun BookDocumentBoxStyle.withoutLooks() = BookDocumentBoxStyle(
    paddingEm = if (meaning == BookDocumentBoxMeaning.LIST) {
        BookDocumentInsets(left = paddingEm.left, right = paddingEm.right)
    } else {
        BookDocumentInsets()
    },
    marginEm = marginEm.copy(left = 0f, right = 0f),
    meaning = meaning,
)
