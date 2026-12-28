package app.katari.presentation.kit.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastFirstOrNull
import app.katari.presentation.kit.list.DayDate
import app.katari.presentation.kit.list.DayDateAbove
import app.katari.presentation.kit.list.DayDateBeside
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.itemMotion
import app.katari.presentation.kit.theme.KatariTheme

/**
 * The margin a list's dates stand in, [width] wide. It takes [fromRows] of the rows' width, which is less the wider the
 * margin of the screen's frame: the dates hang in that first. The rest of the side room isn't free, as the side dock or
 * a camera cutout covers it.
 */
internal class DateMargin(val width: Dp, val fromRows: Dp)

/** Null where the rows would get too narrow for their dates to stand beside them. */
@Composable
internal fun dateMargin(rowsWidth: Dp, frameMargin: Dp): DateMargin? {
    val textSize = LocalDensity.current.fontScale
    val width = DateWidth * textSize
    val fromRows = (width - frameMargin).coerceAtLeast(0.dp)
    return DateMargin(width, fromRows).takeIf { rowsWidth - fromRows >= NarrowestDatedRows * textSize }
}

internal fun <T> LazyListScope.rowsOfDay(
    state: LazyListState,
    margin: DateMargin?,
    dateKey: String,
    rows: List<T>,
    rowKey: (T) -> Any,
    date: @Composable () -> DayDate,
    onClickDate: (() -> Unit)?,
    row: @Composable LazyItemScope.(T) -> Unit,
) {
    if (margin == null) {
        item(key = dateKey, contentType = DATE_CONTENT) { DayDateAbove(date(), onClickDate, itemMotion()) }
    } else {
        stickyHeader(key = dateKey, contentType = DATE_CONTENT) {
            // The date is drawn outside its item, where a fade would cut it off
            Box(itemMotion(fades = false).besideRows(state, margin, dateKey, rows.size)) {
                DayDateBeside(date(), onClickDate)
            }
        }
    }
    itemsIndexed(items = rows, key = { _, item ->
        rowKey(item)
    }, contentType = { _, _ -> ROW_CONTENT }) { index, item ->
        RowGroupItem(
            position = RowGroupPosition.of(index, rows.size),
            modifier = itemMotion().padding(start = margin?.fromRows ?: KatariTheme.sizes.none),
        ) {
            row(item)
        }
    }
}

/**
 * Takes no more of the list than the gap above the day's card, and puts the date beside that card: level with its top,
 * then held in view as it scrolls by, until its end takes the date along.
 */
private fun Modifier.besideRows(state: LazyListState, margin: DateMargin, key: String, rows: Int): Modifier =
    layout { measurable, constraints ->
        val date = measurable.measure(Constraints.fixedWidth(margin.width.roundToPx()))
        val gap = KatariTheme.spacing.m.roundToPx()
        val edge = KatariTheme.spacing.s.roundToPx()
        // From the start of the rows, whose card keeps its own margin after the room the dates take
        val start = margin.fromRows + KatariTheme.spacing.m - GapToCard - margin.width
        layout(constraints.maxWidth, gap) {
            date.placeRelative(start.roundToPx(), state.layoutInfo.dateTop(key, rows, gap, edge, date.height))
        }
    }

/** Where a date goes from the top of its own item, which the list itself holds at its very top, under the app bar. */
private fun LazyListLayoutInfo.dateTop(key: String, rows: Int, gap: Int, edge: Int, height: Int): Int {
    val header = visibleItemsInfo.fastFirstOrNull { it.key == key } ?: return gap
    val held = maxOf(gap, edge - header.offset)
    val lastRow = visibleItemsInfo.fastFirstOrNull { it.index == header.index + rows } ?: return held
    // Into the gap under the card, as a date with its year is taller than a single row
    return minOf(held, lastRow.offset + lastRow.size + gap - height - header.offset)
}

private val DateWidth = 48.dp
private val GapToCard = 6.dp
private val NarrowestDatedRows = 300.dp
private const val DATE_CONTENT = "date"
private const val ROW_CONTENT = "row"
