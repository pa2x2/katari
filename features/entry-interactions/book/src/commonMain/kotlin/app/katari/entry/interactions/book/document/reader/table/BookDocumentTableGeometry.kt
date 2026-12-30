package app.katari.entry.interactions.book.document.reader.table

import androidx.compose.ui.unit.IntRect
import app.katari.entry.interactions.book.document.model.BookDocumentTableLayout
import kotlin.math.ceil

internal data class BookDocumentTableGeometry(
    val cells: List<IntRect>,
    val width: Int,
    val height: Int,
)

/**
 * What a cell asks of its row and column.
 *
 * @property frame borders and padding around the text, in pixels.
 * @property width the width the book gives the cell, if any; its text can make it wider and its table narrower.
 */
internal class BookDocumentTableCellSpec(val text: BookDocumentTableCellText, val frame: IntRect, val width: Int?)

/**
 * Measures text without composing offscreen selection, link, or layout nodes. With [fillsWidth] the columns share the
 * room a narrower table leaves of [availableWidth].
 */
internal fun measureBookDocumentTable(
    grid: BookDocumentTableLayout,
    specs: List<BookDocumentTableCellSpec>,
    measurer: BookDocumentTableTextMeasurer,
    availableWidth: Int,
    fillsWidth: Boolean,
): BookDocumentTableGeometry {
    val cells = grid.rows.flatMapIndexed { row, value -> value.placements.map { row to it } }
    val widths = IntArray(grid.columnCount)
    val minimumWidths = IntArray(grid.columnCount)
    specs.forEachIndexed { index, spec ->
        val intrinsics = measurer.intrinsics(spec.text)
        val placement = cells[index].second
        val frame = spec.frame.left + spec.frame.right
        fun distribute(destination: IntArray, desired: Int) {
            val current = (placement.column until placement.column + placement.cell.columnSpan).sumOf {
                destination[it]
            }
            if (desired > current) {
                val extra = (desired - current + placement.cell.columnSpan - 1) / placement.cell.columnSpan
                repeat(placement.cell.columnSpan) { destination[placement.column + it] += extra }
            }
        }
        val minimum = (ceil(intrinsics.minIntrinsicWidth).toInt() + frame).coerceAtMost(availableWidth)
        distribute(minimumWidths, minimum)
        val wanted = spec.width ?: (ceil(intrinsics.maxIntrinsicWidth).toInt() + frame)
        distribute(widths, wanted.coerceAtMost(availableWidth))
    }
    widths.indices.forEach { widths[it] = maxOf(widths[it], minimumWidths[it]) }
    val preferredWidth = widths.sum()
    val minimumWidth = minimumWidths.sum()
    if (preferredWidth > availableWidth && preferredWidth > minimumWidth) {
        val remaining = (availableWidth - minimumWidth).coerceAtLeast(0)
        widths.indices.forEach { column ->
            val flexibleWidth = (widths[column] - minimumWidths[column]).toLong()
            widths[column] = minimumWidths[column] +
                (flexibleWidth * remaining / (preferredWidth - minimumWidth)).toInt()
        }
    } else if (fillsWidth && preferredWidth in 1 until availableWidth) {
        // The room goes to the columns the book gives no width, in proportion to what they hold
        val sized = specs.indices.filter { specs[it].width != null }.mapTo(mutableSetOf()) { cells[it].second.column }
        val growing = widths.indices.filter { it !in sized && widths[it] > 0 }.ifEmpty { widths.indices.toList() }
        val growingWidth = growing.sumOf { widths[it] }.toLong()
        val room = availableWidth - preferredWidth
        val shares = growing.map { (widths[it] * room / growingWidth).toInt() }
        growing.forEachIndexed { index, column -> widths[column] += shares[index] }
        // What rounding leaves, so a border around the table meets its last column
        widths[growing.last()] += room - shares.sum()
    }
    val cellHeights = specs.mapIndexed { index, spec ->
        val placement = cells[index].second
        val width = (placement.column until placement.column + placement.cell.columnSpan).sumOf { widths[it] }
        val textWidth = (width - spec.frame.left - spec.frame.right).coerceAtLeast(0)
        measurer.height(spec.text, textWidth) + spec.frame.top + spec.frame.bottom
    }
    val heights = IntArray(cells.maxOf { (row, placement) -> row + placement.cell.rowSpan })
    cells.indices.sortedBy { cells[it].second.cell.rowSpan }.forEach { index ->
        val (row, placement) = cells[index]
        val span = placement.cell.rowSpan
        val remaining = cellHeights[index] - (row until row + span).sumOf { heights[it] }
        if (remaining > 0) {
            repeat(span) { offset ->
                heights[row + offset] += remaining / span + if (offset < remaining % span) 1 else 0
            }
        }
    }
    val x = widths.runningFold(0, Int::plus)
    val y = heights.runningFold(0, Int::plus)
    return BookDocumentTableGeometry(
        cells = cells.map { (row, placement) ->
            IntRect(
                x[placement.column],
                y[row],
                x[placement.column + placement.cell.columnSpan],
                y[row + placement.cell.rowSpan],
            )
        },
        width = x.last(),
        height = y.last(),
    )
}
