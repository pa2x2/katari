package app.katari.presentation.kit.list

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import app.katari.presentation.kit.surface.colors
import app.katari.presentation.kit.theme.KatariTheme
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState

/**
 * A row group slice ([RowGroupItem]) a reorderable list lets the person drag to a new place, such as a category in
 * Categories. While it is dragged the row is lifted out of its card as a raised card of its own, and the place it would
 * drop into keeps the card's fill and frame with a dashed outline inside, so the card stays whole around the gap.
 * [modifier] goes on the slice, which moves with the drag; [content] reaches the drag handling through its
 * ReorderableCollectionItemScope, whose drag modifier the row's [ReorderHandle] takes. [reorder] is where the row
 * stands among those it can move between, null for one that stays: the keyboard and screen readers move it from there.
 * The other parameters are [RowGroupItem]'s. Use it instead of a `ReorderableItem` around a [RowGroupItem].
 */
@Composable
fun LazyItemScope.ReorderableRowGroupItem(
    state: ReorderableLazyListState,
    key: Any,
    position: RowGroupPosition,
    reorder: ReorderPosition?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    inSelectedCard: Boolean = false,
    content: @Composable ReorderableCollectionItemScope.() -> Unit,
) {
    // Read while drawing the slot, which the library's own modifier draws outside the layer the drag moves
    var dragging by remember { mutableStateOf(false) }
    ReorderableItem(
        state = state,
        key = key,
        modifier = Modifier.rowGroupSlot(position, visible = { dragging }),
        enabled = enabled,
    ) { isDragging ->
        SideEffect { dragging = isDragging }
        RowGroupItem(
            position = position,
            modifier = modifier,
            selected = selected,
            inSelectedCard = inSelectedCard,
            lifted = isDragging,
        ) {
            ReorderKeys(key, reorder?.takeIf { it.count > 1 }) { content() }
        }
    }
}

/** The place a lifted row at [position] would drop into, drawn while [visible]: the card's fill and frame there. */
@Composable
private fun Modifier.rowGroupSlot(position: RowGroupPosition, visible: () -> Boolean): Modifier {
    val shape = position.sliceShape(MaterialTheme.shapes.large)
    val fill = LocalRowGroupContainer.current.colors(KatariTheme.colors).first
    val colors = KatariTheme.colors
    val sizes = KatariTheme.sizes
    val spacing = KatariTheme.spacing
    val gapShape = KatariTheme.shapes.medium
    return drawBehind {
        if (!visible()) return@drawBehind
        val stroke = sizes.border.toPx()
        inset(horizontal = spacing.m.toPx(), vertical = 0f) {
            drawOutline(shape.createOutline(size, layoutDirection, this), fill)
            drawRowGroupFrame(shape, position.hasSliceAbove, position.hasSliceBelow, colors.outlineVariant, stroke)
            val gap = spacing.xs.toPx()
            inset(gap) {
                val dash = spacing.xs.toPx()
                translate(stroke / 2, stroke / 2) {
                    drawOutline(
                        outline = gapShape.createOutline(
                            Size(size.width - stroke, size.height - stroke),
                            layoutDirection,
                            this,
                        ),
                        color = colors.outline,
                        style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
                    )
                }
            }
        }
    }
}
