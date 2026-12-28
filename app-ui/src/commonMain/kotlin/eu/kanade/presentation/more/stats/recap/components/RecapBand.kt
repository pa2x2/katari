package eu.kanade.presentation.more.stats.recap.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.stats.recap.page.LocalRecapPageForm

/**
 * Lays this part of a picture out from edge to edge of its page, past the margins, and fills it with [color] on to the
 * edge of the window.
 *
 * @param above how far past its top the colour goes on, and [below] past its foot.
 */
@Composable
internal fun Modifier.recapBand(color: Color, above: Dp = 0.dp, below: Dp = 0.dp): Modifier {
    val form = LocalRecapPageForm.current
    return layout { measurable, constraints ->
        val margin = form.sideMargin.roundToPx()
        val width = constraints.maxWidth + 2 * margin
        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        layout(constraints.maxWidth, placeable.height) { placeable.place(-margin, 0) }
    }.drawBehind {
        val start = form.beside.toPx()
        val end = form.beyondEnd.toPx()
        val left = if (layoutDirection == LayoutDirection.Ltr) start else end
        drawRect(
            color,
            topLeft = Offset(-left, -above.toPx()),
            size = Size(size.width + start + end, size.height + (above + below).toPx()),
        )
    }
}
