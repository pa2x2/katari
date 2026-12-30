package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import app.katari.entry.interactions.book.document.model.BookDocumentBlockKind
import app.katari.entry.interactions.book.document.model.BookDocumentBlockRole
import app.katari.entry.interactions.book.document.model.BookDocumentBoxStyle
import app.katari.entry.interactions.book.document.model.BookDocumentInsets
import app.katari.entry.interactions.book.document.model.BookDocumentStyle
import app.katari.entry.interactions.book.document.model.MAX_SPACING_EM
import app.katari.entry.interactions.book.format.html.prosechapter.HtmlProseChapterContract

/**
 * Blocks stacked below one another as they are parsed, and the blank lines met since the last of them. Blank lines keep
 * the margins around them apart, where the margins of two blocks that touch overlap into one.
 */
internal class HtmlProseBlockFlow : ArrayList<HtmlProseParsedBlock>() {
    private var blank = BlankSpace.None

    fun addBlankLines(lines: Int, style: BookDocumentStyle) {
        if (lines == 0) return
        val marginAbove = if (blank == BlankSpace.None) {
            style.spacingBeforeEm - (lastOrNull()?.style?.spacingAfterEm ?: 0f)
        } else {
            maxOf(blank.marginBelowEm, style.spacingBeforeEm)
        }
        blank = BlankSpace(
            heightEm = blank.heightEm + marginAbove.coerceAtLeast(0f) + style.blankLinesEm(lines),
            marginBelowEm = style.spacingAfterEm,
        )
    }

    /** Puts the blank lines met so far above the block at [index], the first added since, if one was. */
    fun spaceAbove(index: Int) {
        if (index == size) return
        val space = takeBlankSpace()
        if (space == BlankSpace.None) return
        val block = this[index]
        val previousMargin = getOrNull(index - 1)?.style?.spacingAfterEm ?: 0f
        this[index] = block.withSpacing(
            before = previousMargin + space.heightEm + maxOf(space.marginBelowEm, block.style.spacingBeforeEm),
        )
    }

    /** Puts the blank lines met since the last block below it, where nothing follows in the same box. */
    fun spaceBelowLast() {
        val space = takeBlankSpace()
        if (space == BlankSpace.None || isEmpty()) return
        this[lastIndex] = last().withSpacing(
            after = last().style.spacingAfterEm + space.heightEm + space.marginBelowEm,
        )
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
        val top = (space.heightEm + space.marginBelowEm).coerceAtMost(MAX_SPACING_EM)
        enclose(start, HtmlProseParsedBox(BookDocumentBoxStyle(marginEm = BookDocumentInsets(top = top))))
    }

    /** The height of blank lines beyond the margin of the block above them, and the margin of the last below it. */
    data class BlankSpace(val heightEm: Float, val marginBelowEm: Float) {
        companion object {
            val None = BlankSpace(0f, 0f)
        }
    }
}

/**
 * Puts the blocks added since [start] inside [box], and makes plain paragraphs in a box that draws something
 * callouts. A box is dropped when it would nest deeper than the document model allows.
 */
internal fun MutableList<HtmlProseParsedBlock>.enclose(start: Int, box: HtmlProseParsedBox) {
    if (start == size) return
    if (subList(start, size).any { it.boxes.size >= HtmlProseChapterContract.MAX_BOX_DEPTH }) return
    for (index in start until size) {
        val block = this[index]
        this[index] = block.copy(
            boxes = listOf(box) + block.boxes,
            role = if (box.style.decorated && block.role.kind == BookDocumentBlockKind.PARAGRAPH) {
                BookDocumentBlockRole(BookDocumentBlockKind.CALLOUT)
            } else {
                block.role
            },
        )
    }
}

/**
 * Spaces the blocks one element was split into since [start], such as a paragraph broken by blank lines or by a
 * picture of its own, the way a browser draws the element: its top margin above the first block, its bottom margin
 * below the last, and no gap where it was split, except for [blankLinesAbove] the first block and the blank lines
 * below the block at each index of [blankLinesBelow].
 */
internal fun MutableList<HtmlProseParsedBlock>.spaceSplitElement(
    start: Int,
    elementStyle: BookDocumentStyle,
    blankLinesAbove: Int,
    blankLinesBelow: Map<Int, Int>,
) {
    for (index in start until size) {
        val block = this[index]
        this[index] = block.withSpacing(
            before = if (index == start) {
                elementStyle.spacingBeforeEm + elementStyle.blankLinesEm(blankLinesAbove)
            } else {
                0f
            },
            after = (if (index == lastIndex) elementStyle.spacingAfterEm else 0f) +
                elementStyle.blankLinesEm(blankLinesBelow[index] ?: 0),
        )
    }
}

private fun HtmlProseParsedBlock.withSpacing(
    before: Float = style.spacingBeforeEm,
    after: Float = style.spacingAfterEm,
): HtmlProseParsedBlock = copy(
    style = style.copy(
        flow = style.flow.copy(
            spacingBeforeEm = before.coerceAtMost(MAX_SPACING_EM),
            spacingAfterEm = after.coerceAtMost(MAX_SPACING_EM),
        ),
    ),
)

private fun BookDocumentStyle.blankLinesEm(lines: Int): Float = lines * lineHeightScale * fontSizeScale
