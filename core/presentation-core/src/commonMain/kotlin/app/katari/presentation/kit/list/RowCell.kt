package app.katari.presentation.kit.list

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color

/**
 * One cell of a row group card's line of several columns. It is as tall as the line's tallest row, which a shorter row
 * in it doesn't know, so the line sets [height] once it is measured.
 */
internal class RowCell {
    var height by mutableIntStateOf(0)
}

/** The cell the row here is in; null in a card or list of one column. */
internal val LocalRowCell = compositionLocalOf<RowCell?> { null }

/** Fills the whole of [cell] behind the row at its top, however short the row is. */
internal fun Modifier.fillRowCell(cell: RowCell, color: Color): Modifier = drawBehind {
    drawRect(color, size = Size(size.width, cell.height.toFloat()))
}
