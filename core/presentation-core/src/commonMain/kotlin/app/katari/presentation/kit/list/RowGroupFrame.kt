package app.katari.presentation.kit.list

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.LayoutDirection
import app.katari.presentation.kit.focus.RowFocus
import app.katari.presentation.kit.focus.focusFramesShown
import app.katari.presentation.kit.theme.KatariTheme

/**
 * Draws one slice's part of its row group card's hairline frame over the slice. A card is composed slice by slice, so
 * each slice strokes the card's outline as if the card ran on past the edges where it continues ([continuesAbove],
 * [continuesBelow]), clipped to itself, which keeps the sides unbroken from slice to slice. The bottom edge of a line
 * above a shorter last line is left open for the first [openBottomFraction] of its width, where that line goes on.
 * [shape] is the slice's own shape, square where the card continues. [selectedCard] draws the frame in the accent, for
 * the card that holds the selected row.
 */
@Composable
internal fun Modifier.rowGroupFrame(
    shape: Shape,
    continuesAbove: Boolean,
    continuesBelow: Boolean,
    selectedCard: Boolean,
    openBottomFraction: Float = 0f,
): Modifier {
    val colors = KatariTheme.colors
    val color = if (selectedCard) colors.primary else colors.outlineVariant
    val width = KatariTheme.sizes.border
    return drawWithContent {
        drawContent()
        drawRowGroupFrame(shape, continuesAbove, continuesBelow, color, width.toPx(), openBottomFraction)
    }
}

/** Strokes a row group slice's part of its card's frame, as [rowGroupFrame] describes, over the whole draw area. */
internal fun DrawScope.drawRowGroupFrame(
    shape: Shape,
    continuesAbove: Boolean,
    continuesBelow: Boolean,
    color: Color,
    stroke: Float,
    openBottomFraction: Float = 0f,
) {
    // Past any corner, so the edge it stands for lies outside the slice
    val reach = size.width
    val top = if (continuesAbove) -reach else 0f
    val bottom = if (continuesBelow) size.height + reach else size.height
    val outline = shape.createOutline(Size(size.width - stroke, bottom - top - stroke), layoutDirection, this)
    clipRect {
        if (openBottomFraction > 0f && !continuesBelow) {
            // Short of the shorter line's side by a stroke, so the two meet at the inner corner without a notch
            val openWidth = size.width * openBottomFraction - stroke
            val (left, right) = if (layoutDirection == LayoutDirection.Ltr) {
                stroke to openWidth
            } else {
                size.width - openWidth to size.width - stroke
            }
            clipRect(left, size.height - stroke, right, size.height, ClipOp.Difference) {
                translate(stroke / 2, top + stroke / 2) { drawOutline(outline, color, style = Stroke(stroke)) }
            }
        } else {
            translate(stroke / 2, top + stroke / 2) { drawOutline(outline, color, style = Stroke(stroke)) }
        }
    }
}

/**
 * Rings a row group slice while [row] in it has keyboard focus, or the focused cell at [area] of a card line whose rows
 * wrap into columns. The ring follows [shape] on the slice's own edge, over the hairline: outside it, the ring would be
 * cut off where a sheet or page scrolls the card's first or last row to its edge.
 */
@Composable
internal fun Modifier.rowGroupFocusRing(
    row: RowFocus,
    shape: CornerBasedShape,
    area: DrawScope.() -> Rect = { size.toRect() },
): Modifier {
    val shown = row.focused && focusFramesShown()
    val color = KatariTheme.colors.primary
    val width = KatariTheme.sizes.selectedBorder
    return drawWithContent {
        drawContent()
        if (!shown) return@drawWithContent
        val stroke = width.toPx()
        val bounds = area()
        val outline = shape.createOutline(Size(bounds.width - stroke, bounds.height - stroke), layoutDirection, this)
        translate(bounds.left + stroke / 2, bounds.top + stroke / 2) {
            drawOutline(outline, color, style = Stroke(stroke))
        }
    }
}
