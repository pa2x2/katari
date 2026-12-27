package app.katari.entry.interactions.book.format.pdf.block

import app.katari.entry.interactions.book.format.pdf.page.PdfLine
import app.katari.entry.interactions.book.format.pdf.page.PdfTextMeasures
import kotlin.math.abs
import kotlin.math.roundToInt

/** The edges the lines of a page keep to, column by column. */
internal class PdfColumns(
    lines: List<PdfLine>,
    private val pageWidth: Float,
    private val measures: PdfTextMeasures,
) {
    private val bodyLines = lines.filter { !measures.isHeading(it.size) && !measures.isNote(it.size) }
    private val columns = mutableMapOf<Int, Column>()

    fun of(line: PdfLine): Column = columns.getOrPut(line.left.roundToInt()) {
        val lines = bodyLines.filter { abs(it.left - line.left) < measures.bodySize * MAX_INDENT }
        Column(
            left = lines.groupingBy { it.left.roundToInt() }.eachCount().maxByOrNull { it.value }?.key?.toFloat()
                ?: line.left,
            right = lines.maxOfOrNull(PdfLine::right) ?: line.right,
        )
    }

    fun isCentred(line: PdfLine): Boolean {
        // A centred line may start anywhere, so the column is what stands over and under it, or the whole page where
        // that is no running text either.
        val over = bodyLines.filter { it.left < line.right && line.left < it.right }
            .let { lines -> lines.filter { it !== line }.ifEmpty { lines } }
        val left = over.minOfOrNull(PdfLine::left) ?: 0f
        val right = over.maxOfOrNull(PdfLine::right) ?: 0f
        val isColumn = right - left > pageWidth * MIN_COLUMN_WIDTH
        val before = line.left - if (isColumn) left else 0f
        val after = (if (isColumn) right else pageWidth) - line.right
        return before > measures.bodySize * MIN_CENTRED_MARGIN && abs(before - after) < measures.bodySize
    }

    class Column(val left: Float, private val right: Float) {
        val width get() = right - left
    }

    private companion object {
        /** In sizes of the body text. */
        const val MAX_INDENT = 4f
        const val MIN_CENTRED_MARGIN = 2f

        /** A share of the page's width, which the columns of a page with two still go past. */
        const val MIN_COLUMN_WIDTH = 0.35f
    }
}
