package app.katari.presentation.kit.list

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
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
 * Whether a row inside the element this tracks has focus that came from the keyboard. Pointer and touch focus, such as
 * a tapped text field, keep to the row's own highlight.
 */
private class KeyboardFocus(private val inputModes: InputModeManager) {
    private var focused by mutableStateOf(false)

    val modifier = Modifier.onFocusChanged { focused = it.hasFocus }

    val active: Boolean get() = focused && inputModes.inputMode == InputMode.Keyboard
}

@Composable
private fun rememberKeyboardFocus(): KeyboardFocus {
    val inputModes = LocalInputModeManager.current
    return remember(inputModes) { KeyboardFocus(inputModes) }
}

/**
 * Raises a lazy list item over the items around it while a row inside has keyboard focus, so the focus ring one of its
 * cells draws ([rowGroupFocusRing]) isn't covered where it reaches past the item.
 */
@Composable
internal fun Modifier.raisedWhileKeyboardFocused(): Modifier {
    val focus = rememberKeyboardFocus()
    return zIndex(if (focus.active) 1f else 0f).then(focus.modifier)
}

/**
 * Rings a row group slice while a row inside it has keyboard focus, or the focused cell at [area] of a card line whose
 * rows wrap into columns. The ring follows [shape]'s corners a gap outside the hairline and is raised over the slice's
 * siblings, which it overlaps. It is drawn outside the slice's clip, so it isn't cut off at the card's edge.
 */
@Composable
internal fun Modifier.rowGroupFocusRing(
    shape: CornerBasedShape,
    area: DrawScope.() -> Rect = { size.toRect() },
): Modifier {
    val focus = rememberKeyboardFocus()
    val color = KatariTheme.colors.primary
    val width = KatariTheme.sizes.selectedBorder
    return zIndex(if (focus.active) 1f else 0f)
        .then(focus.modifier)
        .drawWithContent {
            drawContent()
            if (!focus.active) return@drawWithContent
            val stroke = width.toPx()
            // The ring's centre line: a stroke's gap outside the slice, then half the ring's own width
            val offset = stroke * 1.5f
            val bounds = area()
            fun CornerSize.grown(): CornerRadius {
                val radius = toPx(bounds.size, this@drawWithContent)
                return if (radius > 0f) CornerRadius(radius + offset) else CornerRadius.Zero
            }
            val ltr = layoutDirection == LayoutDirection.Ltr
            val ring = RoundRect(
                rect = bounds.inflate(offset),
                topLeft = (if (ltr) shape.topStart else shape.topEnd).grown(),
                topRight = (if (ltr) shape.topEnd else shape.topStart).grown(),
                bottomRight = (if (ltr) shape.bottomEnd else shape.bottomStart).grown(),
                bottomLeft = (if (ltr) shape.bottomStart else shape.bottomEnd).grown(),
            )
            drawPath(Path().apply { addRoundRect(ring) }, color, style = Stroke(stroke))
        }
}
