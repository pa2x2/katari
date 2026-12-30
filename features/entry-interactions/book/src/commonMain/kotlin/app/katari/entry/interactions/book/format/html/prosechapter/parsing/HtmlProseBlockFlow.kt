package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import app.katari.entry.interactions.book.document.model.BookDocumentBlockKind
import app.katari.entry.interactions.book.document.model.BookDocumentBlockRole
import app.katari.entry.interactions.book.document.model.BookDocumentBoxMeaning
import app.katari.entry.interactions.book.document.model.BookDocumentBoxStyle
import app.katari.entry.interactions.book.document.model.BookDocumentInsets
import app.katari.entry.interactions.book.document.model.BookDocumentStyle
import app.katari.entry.interactions.book.document.model.MAX_SPACING_EM
import app.katari.entry.interactions.book.format.html.prosechapter.HtmlProseChapterContract
import app.katari.entry.interactions.book.format.html.prosechapter.style.framed

/**
 * Blocks stacked below one another as they are parsed, and the blank lines met since the last of them. Blank lines keep
 * the margins around them apart, where the margins of two blocks that touch overlap into one.
 */
internal class HtmlProseBlockFlow : ArrayList<HtmlProseParsedBlock>() {
    private var blank = BlankSpace.None

    fun addBlankLines(lines: Int, style: BookDocumentStyle) = addBlankSpace(style.blankLinesEm(lines), style)

    /** Leaves [heightEm] empty, between the margins of an element with [style]. */
    fun addBlankSpace(heightEm: Float, style: BookDocumentStyle) {
        if (heightEm <= 0f) return
        val marginAbove = if (blank == BlankSpace.None) {
            style.spacingBeforeEm - marginBelowEm(lastIndex)
        } else {
            maxOf(blank.marginBelowEm, style.spacingBeforeEm)
        }
        blank = BlankSpace(
            heightEm = blank.heightEm + marginAbove.coerceAtLeast(0f) + heightEm,
            marginBelowEm = style.spacingAfterEm,
        )
    }

    /** Puts the blank lines met so far above the block at [index], the first added since, if one was. */
    fun spaceAbove(index: Int) {
        if (index == size) return
        val space = takeBlankSpace()
        if (space == BlankSpace.None) return
        this[index] = this[index].withSpacingOutside(space.above(index), this[index].style.spacingAfterEm)
    }

    /** Puts the blank lines met since the last block below it, where nothing follows in the same box. */
    fun spaceBelowLast() {
        val space = takeBlankSpace()
        if (space == BlankSpace.None || isEmpty()) return
        val after = last().style.spacingAfterEm + space.heightEm + space.marginBelowEm
        this[lastIndex] = last().withSpacing(last().style.spacingBeforeEm, after)
    }

    /** Takes the blank lines above an element whose box they must stay out of, until [restoreAbove] puts them back. */
    fun takeBlankSpace(): BlankSpace = blank.also { blank = BlankSpace.None }

    /** Puts [space] above the box around the blocks added since [start], or keeps it for the next block if none were. */
    fun restoreAbove(start: Int, space: BlankSpace) {
        if (space == BlankSpace.None) return
        if (start == size) {
            blank = BlankSpace(
                space.heightEm + blank.heightEm,
                if (blank == BlankSpace.None) space.marginBelowEm else blank.marginBelowEm,
            )
            return
        }
        val top = space.above(start).coerceAtMost(MAX_SPACING_EM)
        enclose(start, HtmlProseParsedBox(BookDocumentBoxStyle(marginEm = BookDocumentInsets(top = top))))
    }

    // The margins on either side of the lines stay apart, but a block's margins overlap the one above it
    private fun BlankSpace.above(index: Int): Float =
        marginBelowEm(index - 1) + heightEm + maxOf(marginBelowEm, marginAboveEm(index))

    /** The height of blank lines beyond the margin of the block above them, and the margin of the last below it. */
    data class BlankSpace(val heightEm: Float, val marginBelowEm: Float) {
        companion object {
            val None = BlankSpace(0f, 0f)
        }
    }
}

/** The margin above the block at [index] and the boxes that start with it, as far as nothing frames it. */
private fun List<HtmlProseParsedBlock>.marginAboveEm(index: Int): Float {
    val block = getOrNull(index) ?: return 0f
    return block.boxes.foldRight(block.style.spacingBeforeEm) { box, margin ->
        if (box.style.framedAbove) box.style.marginEm.top else maxOf(margin, box.style.marginEm.top)
    }
}

/** The same below the block at [index] and the boxes that end with it. */
private fun List<HtmlProseParsedBlock>.marginBelowEm(index: Int): Float {
    val block = getOrNull(index) ?: return 0f
    return block.boxes.foldRight(block.style.spacingAfterEm) { box, margin ->
        if (box.style.framedBelow) box.style.marginEm.bottom else maxOf(margin, box.style.marginEm.bottom)
    }
}

/**
 * Puts the blocks added since [start] inside [box], and makes plain paragraphs in it what the box makes of them. A box
 * is dropped when it would nest deeper than the document model allows.
 */
internal fun MutableList<HtmlProseParsedBlock>.enclose(start: Int, box: HtmlProseParsedBox) {
    if (start == size) return
    val kind = when {
        box.style.meaning == BookDocumentBoxMeaning.LIST -> BookDocumentBlockKind.LIST_ITEM
        box.style.meaning == BookDocumentBoxMeaning.QUOTE -> BookDocumentBlockKind.QUOTE
        box.style.decorated -> BookDocumentBlockKind.CALLOUT
        else -> null
    }
    if (kind != null) {
        changeRoles(start) { role ->
            if (role.kind == BookDocumentBlockKind.PARAGRAPH) BookDocumentBlockRole(kind) else role
        }
    }
    if (subList(start, size).any { it.boxes.size >= HtmlProseChapterContract.MAX_BOX_DEPTH }) return
    for (index in start until size) this[index] = this[index].copy(boxes = listOf(box) + this[index].boxes)
}

internal fun MutableList<HtmlProseParsedBlock>.changeRoles(
    start: Int,
    change: (BookDocumentBlockRole) -> BookDocumentBlockRole,
) {
    for (index in start until size) this[index] = this[index].let { it.copy(role = change(it.role)) }
}

/**
 * Spaces the blocks one element was split into since [start], such as a paragraph broken by blank lines or by a
 * picture of its own, the way a browser draws the element: its top margin above the first block, its bottom margin
 * below the last, and no gap where it was split, except for [blankLinesAbove] the first block and the blank lines
 * below the block at each index of [blankLinesBelow]. A floated picture is beside the element's text, not above it, so
 * the text keeps the margins.
 */
internal fun MutableList<HtmlProseParsedBlock>.spaceSplitElement(
    start: Int,
    elementStyle: BookDocumentStyle,
    blankLinesAbove: Int,
    blankLinesBelow: Map<Int, Int>,
) {
    val inFlow = (start until size).filter { this[it].style.flow.float == null }.ifEmpty { (start until size).toList() }
    for (index in start until size) {
        val before = if (index == inFlow.first()) {
            elementStyle.spacingBeforeEm + elementStyle.blankLinesEm(blankLinesAbove)
        } else {
            0f
        }
        val after = (if (index == inFlow.last()) elementStyle.spacingAfterEm else 0f) +
            elementStyle.blankLinesEm(blankLinesBelow[index] ?: 0)
        this[index] = this[index].withSpacingOutside(before, after)
    }
}

private fun HtmlProseParsedBlock.withSpacing(beforeEm: Float, afterEm: Float) = copy(
    style = style.copy(
        flow = style.flow.copy(
            spacingBeforeEm = beforeEm.coerceAtMost(MAX_SPACING_EM),
            spacingAfterEm = afterEm.coerceAtMost(MAX_SPACING_EM),
        ),
    ),
)

/** Spaces a block that is alone in the boxes around it, such as a picture with a border, on the outside of them. */
private fun HtmlProseParsedBlock.withSpacingOutside(beforeEm: Float, afterEm: Float): HtmlProseParsedBlock {
    if (boxes.none { it.style.framed }) return withSpacing(beforeEm, afterEm)
    val margins = BookDocumentInsets(
        top = beforeEm.coerceAtMost(MAX_SPACING_EM),
        bottom = afterEm.coerceAtMost(MAX_SPACING_EM),
    )
    return withSpacing(0f, 0f)
        .copy(boxes = listOf(HtmlProseParsedBox(BookDocumentBoxStyle(marginEm = margins))) + boxes)
}

private fun BookDocumentStyle.blankLinesEm(lines: Int): Float = lines * lineHeightScale * fontSizeScale
