package app.katari.presentation.kit.navigation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A row of tool buttons laid over media, such as a player's controls under its timeline: the leading ones from the
 * start, the [trailing][mediaToolbarSlot] ones against the end. When the row runs out of room, [MediaToolbarButton]s
 * show only their icon, the lowest `labelDropOrder` first. Then the buttons [always shown][mediaToolbarSlot], such as a
 * player's Play, are kept whole, then the trailing ones from the end, so the actions at the end stay reachable in a
 * narrow window, and the leading ones share what is left; a button left no room is left out. A slot that [fills
 * leftover room][mediaToolbarSlot], such as the name of the chapter playing, takes only what the buttons leave once
 * each shows its label, and is left out when that is narrower than it can be.
 */
@Composable
fun MediaToolbar(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val gap = KatariTheme.spacing.xs
    val measurePolicy = remember(gap) { MediaToolbarMeasurePolicy(gap) }
    Layout(content = content, modifier = modifier.fillMaxWidth(), measurePolicy = measurePolicy)
}

/**
 * Measures a [MediaToolbar]. Its widest, as `IntrinsicSize.Max` asks, holds every button with its label and what
 * fills leftover room whole, so a toolbar as wide as its content, such as one in a pill, shows them all where the
 * window has room.
 */
private class MediaToolbarMeasurePolicy(private val gap: Dp) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val gapPx = gap.roundToPx()
        val slots = measurables.map { it.layoutId as? ToolbarSlot ?: ToolbarSlot.Leading }
        // A slot that fills leftover room asks for none of its own, so no label drops to make room for it
        val widths = measurables.mapIndexed { index, measurable ->
            if (slots[index].fillsLeftover) 0 else measurable.maxIntrinsicWidth(constraints.maxHeight)
        }.toMutableList()
        val gaps = gapPx * (measurables.size - 1).coerceAtLeast(0)
        val rowWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else widths.sum() + gaps
        slots.indices
            .filter { slots[it].labelDropOrder != null }
            .sortedBy { slots[it].labelDropOrder }
            .forEach { index ->
                if (widths.sum() + gaps > rowWidth) {
                    widths[index] = measurables[index].minIntrinsicWidth(constraints.maxHeight)
                }
            }

        var remaining = (rowWidth - gaps).coerceAtLeast(0)
        val placeables = arrayOfNulls<Placeable>(measurables.size)
        // The trailing buttons get their room from the end, so the first of them is left out first
        val measureOrder = slots.indices.sortedWith(
            compareBy<Int> { slots[it].measureTurn }.thenBy { if (slots[it].trailing) -it else it },
        )
        measureOrder.forEach { index ->
            val width = if (slots[index].fillsLeftover) {
                val measurable = measurables[index]
                measurable.maxIntrinsicWidth(constraints.maxHeight).coerceAtMost(remaining)
                    .takeIf { it >= measurable.minIntrinsicWidth(constraints.maxHeight) }
                    ?: 0
            } else {
                // A button with less room than it needs would be drawn squeezed, so it is left out instead
                widths[index].takeIf { it <= remaining } ?: 0
            }
            val placeable = measurables[index].measure(Constraints(maxWidth = width, maxHeight = constraints.maxHeight))
            placeables[index] = placeable
            remaining = (remaining - placeable.width).coerceAtLeast(0)
        }
        val measured = placeables.map { requireNotNull(it) }
        val height = (measured.maxOfOrNull { it.height } ?: 0).coerceIn(constraints.minHeight, constraints.maxHeight)

        return layout(rowWidth, height) {
            var start = 0
            var end = rowWidth
            measured.forEachIndexed { index, placeable ->
                if (!slots[index].trailing && placeable.width > 0) {
                    placeable.placeRelative(start, (height - placeable.height) / 2)
                    start += placeable.width + gapPx
                }
            }
            measured.indices.reversed().forEach { index ->
                val placeable = measured[index]
                if (slots[index].trailing) {
                    end -= placeable.width
                    placeable.placeRelative(end, (height - placeable.height) / 2)
                    end -= gapPx
                }
            }
        }
    }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(
        measurables: List<IntrinsicMeasurable>,
        height: Int,
    ): Int {
        val gaps = gap.roundToPx() * (measurables.size - 1).coerceAtLeast(0)
        return measurables.sumOf { it.maxIntrinsicWidth(height) } + gaps
    }
}

/**
 * Where a button of a [MediaToolbar] goes: against the end when [trailing], and, for a [MediaToolbarButton], how early
 * it drops its label when the row is short of room, lowest first; null keeps the button whole. [alwaysShown] keeps the
 * button however short the row, as for a player's Play and episode buttons, which leave the rest to drop.
 * [fillsLeftover] gives the slot only the room the other buttons leave, as for the name of the chapter playing. A kit
 * button that wraps itself takes the slot from a box around it.
 */
fun Modifier.mediaToolbarSlot(
    trailing: Boolean = false,
    labelDropOrder: Int? = null,
    alwaysShown: Boolean = false,
    fillsLeftover: Boolean = false,
): Modifier = layoutId(ToolbarSlot(trailing, labelDropOrder, alwaysShown, fillsLeftover))

private data class ToolbarSlot(
    val trailing: Boolean,
    val labelDropOrder: Int?,
    val alwaysShown: Boolean,
    val fillsLeftover: Boolean,
) {
    // The buttons always shown are measured first, then the trailing ones, the leading ones, and what fills leftover
    // room last
    val measureTurn: Int
        get() = when {
            alwaysShown -> 0
            trailing -> 1
            fillsLeftover -> 3
            else -> 2
        }

    companion object {
        val Leading = ToolbarSlot(trailing = false, labelDropOrder = null, alwaysShown = false, fillsLeftover = false)
    }
}
