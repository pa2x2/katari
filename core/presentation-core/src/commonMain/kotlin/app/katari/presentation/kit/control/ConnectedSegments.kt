package app.katari.presentation.kit.control

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainWidth
import app.katari.presentation.kit.layout.RowListMaxWidth
import app.katari.presentation.kit.theme.KatariTheme

/**
 * [ConnectedToggle]s in equal shares of one line, each as wide as the widest needs unless the caller stretches the
 * group, or without [equalShares] each as wide as it needs. Where a label doesn't fit its share whole, as at large text sizes, they become a list, one under another;
 * [content] is told, for the corners each one rounds. Stretched, the group stops at a row column's width: past that
 * the options drift too far apart to read as one choice.
 */
@Composable
internal fun ConnectedSegments(
    modifier: Modifier,
    equalShares: Boolean = true,
    content: @Composable (stacked: Boolean) -> Unit,
) {
    var stacked by remember { mutableStateOf(false) }
    val rowHeight = KatariTheme.sizes.touchTarget
    Layout(
        content = { content(stacked) },
        modifier = Modifier.widthIn(max = RowListMaxWidth).then(modifier).selectableGroup(),
    ) { options, constraints ->
        val gap = ButtonGroupDefaults.ConnectedSpaceBetween.roundToPx()
        val gaps = gap * (options.size - 1).coerceAtLeast(0)
        val wanted = options.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val widest = wanted.maxOrNull() ?: 0
        val narrowest = options.maxOfOrNull { it.minIntrinsicWidth(Constraints.Infinity) } ?: 0
        val ownWidths = !equalShares && wanted.sum() + gaps <= constraints.maxWidth
        val fits = ownWidths || narrowest * options.size + gaps <= constraints.maxWidth
        stacked = !fits
        if (fits) {
            val width = constraints.constrainWidth((if (ownWidths) wanted.sum() else widest * options.size) + gaps)
            val share = (width - gaps) / options.size.coerceAtLeast(1)
            val placeables = options.mapIndexed { index, option ->
                option.measure(Constraints.fixedWidth(if (ownWidths) wanted[index] else share))
            }
            layout(width, placeables.maxOfOrNull { it.height } ?: 0) {
                var x = 0
                placeables.forEach { placeable ->
                    placeable.placeRelative(x, 0)
                    x += placeable.width + gap
                }
            }
        } else {
            val width = constraints.constrainWidth(widest)
            val option = Constraints(minWidth = width, maxWidth = width, minHeight = rowHeight.roundToPx())
            val placeables = options.map { it.measure(option) }
            layout(width, placeables.sumOf { it.height } + gaps) {
                var y = 0
                placeables.forEach { placeable ->
                    placeable.placeRelative(0, y)
                    y += placeable.height + gap
                }
            }
        }
    }
}
