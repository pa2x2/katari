package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import app.katari.entry.interactions.book.document.model.BookDocumentStyle

/**
 * Spaces the blocks one element was split into since [start], such as a paragraph broken by blank lines or by a
 * picture of its own, the way a browser draws the element: its top margin above the first block, its bottom margin
 * below the last, and no gap where it was split, except below the block at each index of [blankLinesBelow], which a
 * blank-line break follows.
 */
internal fun MutableList<HtmlProseParsedBlock>.spaceSplitElement(
    start: Int,
    elementStyle: BookDocumentStyle,
    blankLinesBelow: Map<Int, Int>,
) {
    for (index in start until size) {
        val block = this[index]
        val below = if (index == lastIndex) {
            elementStyle.spacingAfterEm
        } else {
            blankLinesBelow[index]?.let(block.style::blankLinesEm) ?: 0f
        }
        this[index] = block.copy(
            style = block.style.copy(
                flow = block.style.flow.copy(
                    spacingBeforeEm = if (index == start) elementStyle.spacingBeforeEm else 0f,
                    spacingAfterEm = below,
                ),
            ),
        )
    }
}

/** [block] with [lines] blank lines below it, as a browser leaves at a blank-line break after it. */
internal fun HtmlProseParsedBlock.withBlankLinesBelow(lines: Int): HtmlProseParsedBlock =
    copy(style = style.copy(flow = style.flow.copy(spacingAfterEm = style.blankLinesEm(lines))))

private fun BookDocumentStyle.blankLinesEm(lines: Int): Float =
    (lines * lineHeightScale).coerceIn(0f, MAX_BLANK_LINES_EM)

// The most spacing the document model allows
private const val MAX_BLANK_LINES_EM = 8f
