package app.katari.presentation.kit.button

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import app.katari.presentation.kit.theme.KatariTheme

/** Buttons measured by [shareOrStack], placed from a given start and top. */
internal class SharedButtons(val height: Int, val place: Placeable.PlacementScope.(start: Int, top: Int) -> Unit)

/**
 * [buttons] across [width]: side by side in equal shares where every label fits its share on one line, otherwise
 * stacked, each as wide as [width] and the main action on top: the last one, or the first with [mainFirst]. A dialog's
 * pair and a screen's main actions are laid out this way, so a long or translated label, or a large font, doesn't wrap
 * inside a button that shares its line.
 */
internal fun shareOrStack(
    buttons: List<Measurable>,
    width: Int,
    gap: Int,
    mainFirst: Boolean = false,
): SharedButtons {
    if (buttons.isEmpty()) return SharedButtons(0) { _, _ -> }
    val share = (width - gap * (buttons.size - 1)) / buttons.size
    if (buttons.all { it.maxIntrinsicWidth(Constraints.Infinity) <= share }) {
        val placeables = buttons.map { it.measure(Constraints.fixedWidth(share)) }
        val height = placeables.maxOf { it.height }
        return SharedButtons(height) { start, top ->
            placeables.forEachIndexed { index, placeable ->
                placeable.placeRelative(start + index * (share + gap), top + (height - placeable.height) / 2)
            }
        }
    }
    val stacked = (if (mainFirst) buttons else buttons.asReversed()).map { it.measure(Constraints.fixedWidth(width)) }
    return SharedButtons(stacked.sumOf { it.height } + gap * (stacked.size - 1)) { start, top ->
        var y = top
        stacked.forEach { placeable ->
            placeable.placeRelative(start, y)
            y += placeable.height + gap
        }
    }
}

/** [buttons] as [shareOrStack] lays them out across the width. */
@Composable
internal fun SharedButtonRow(
    modifier: Modifier = Modifier,
    mainFirst: Boolean = false,
    buttons: @Composable () -> Unit,
) {
    val gap = KatariTheme.spacing.s
    Layout(content = buttons, modifier = modifier) { measurables, constraints ->
        val shared = shareOrStack(measurables, constraints.maxWidth, gap.roundToPx(), mainFirst)
        layout(constraints.maxWidth, shared.height) { shared.place(this, 0, 0) }
    }
}
