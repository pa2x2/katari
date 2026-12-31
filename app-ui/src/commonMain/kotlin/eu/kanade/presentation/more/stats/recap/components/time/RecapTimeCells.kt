package eu.kanade.presentation.more.stats.recap.components.time

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.LocalRecapPalette
import eu.kanade.presentation.more.stats.recap.motion.rememberRecapCount

/**
 * Rows of cells that light up one after another in step with the page's count-up.
 *
 * @param rows each row's cells, at most [columns], in the colour they light up in; null for one that stays faint.
 */
@Composable
internal fun RecapTimeCells(rows: List<List<Color?>>, columns: Int, rowHeight: Dp, rowGap: Dp) {
    val faint = LocalRecapPalette.current.inkFaint
    val count = rememberRecapCount()
    Canvas(Modifier.fillMaxWidth().height(rowHeight * rows.size + rowGap * (rows.size - 1))) {
        val gap = StoryMetrics.timeCellGap.toPx()
        val cell = Size((size.width - gap * (columns - 1)) / columns, rowHeight.toPx())
        val corner = CornerRadius(StoryMetrics.timeCellCorner.toPx())
        val lit = count.value * rows.sumOf { row -> row.count { it != null } }
        var before = 0
        rows.forEachIndexed { rowIndex, row ->
            row.forEachIndexed { column, color ->
                val fromStart = column * (cell.width + gap)
                drawRoundRect(
                    color = if (color != null && before < lit) color else faint,
                    topLeft = Offset(
                        x = if (layoutDirection ==
                            LayoutDirection.Ltr
                        ) {
                            fromStart
                        } else {
                            size.width - fromStart - cell.width
                        },
                        y = rowIndex * (rowHeight + rowGap).toPx(),
                    ),
                    size = cell,
                    cornerRadius = corner,
                )
                if (color != null) before++
            }
        }
    }
}
