package app.katari.entry.interactions.book.document.reader.box

import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBox
import app.katari.entry.interactions.book.document.model.BookDocumentBoxStyle
import app.katari.entry.interactions.book.document.model.BookDocumentContent

/**
 * One block's share of a box. A box spanning several blocks is drawn as one slice per row or page fragment; only the
 * slice that [opens] the box draws its top edge, and only the one that [closes] it its bottom edge.
 *
 * @property topMarginEm room above the top edge, which can be more or less than the box's own margin: neighbouring
 * margins overlap (see [placement]).
 * @property bottomMarginEm the same below the bottom edge.
 */
internal data class BookDocumentBoxSlice(
    val style: BookDocumentBoxStyle,
    val opens: Boolean,
    val closes: Boolean,
    val topMarginEm: Float = if (opens) style.marginEm.top else 0f,
    val bottomMarginEm: Float = if (closes) style.marginEm.bottom else 0f,
)

/** The boxes around each of [blocks], outermost first, so a row finds its own without scanning them all. */
internal class BookDocumentBoxIndex(val blocks: List<BookDocumentBlock>, boxes: List<BookDocumentBox>) {
    private val around: Array<List<BookDocumentBox>> = Array(blocks.size) { emptyList() }

    constructor(content: BookDocumentContent) : this(content.blocks, content.boxes)

    init {
        boxes.forEach { box ->
            for (index in box.firstBlockIndex..box.lastBlockIndex) around[index] = around[index] + box
        }
    }

    fun boxesAround(blockIndex: Int): List<BookDocumentBox> = around.getOrNull(blockIndex).orEmpty()

    /** How many of the innermost boxes around the block at [blockIndex] hold that block alone. */
    fun ownBoxCount(blockIndex: Int): Int = boxesAround(blockIndex)
        .count { it.firstBlockIndex == blockIndex && it.lastBlockIndex == blockIndex }
}
