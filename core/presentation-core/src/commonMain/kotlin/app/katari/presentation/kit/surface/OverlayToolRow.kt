package app.katari.presentation.kit.surface

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import app.katari.presentation.kit.content.ReadableLine
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.AppBarActionsRow
import app.katari.presentation.kit.theme.KatariTheme

/**
 * An overlay panel's row of tools after a [label] that says what they work on, such as a reader's text tools after
 * the languages they translate between. The label keeps a readable width, about 30 characters or all of it when
 * shorter: the icon [actions] that would squeeze it fold into ⋮ from the end of their list, as an app bar's do, and
 * only once all of them have does it shorten. [end] always shows, after the actions, such as the panel's Close. The
 * row is as wide as what it holds; fill the width with the modifier to keep the tools at the panel's end.
 */
@Composable
fun OverlayToolRow(
    actions: List<AppBar.AppBarAction>,
    modifier: Modifier = Modifier,
    end: @Composable () -> Unit = {},
    label: @Composable () -> Unit,
) {
    val spacing = KatariTheme.spacing
    val readableLine = ReadableLine
    Layout(
        contents = listOf(
            label,
            {
                AppBarActionsRow(reservedWidth = KatariTheme.sizes.none) {
                    AppBarActions(actions)
                    end()
                }
            },
        ),
        modifier = modifier.padding(start = spacing.l, end = spacing.xs),
    ) { (labelSlot, toolsSlot), constraints ->
        val gap = spacing.s.roundToPx()
        val labelMeasurable = labelSlot.firstOrNull()
        val kept = labelMeasurable
            ?.let { minOf(it.maxIntrinsicWidth(constraints.maxHeight), readableLine.roundToPx()) + gap }
            ?: 0
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val toolsMeasurable = toolsSlot.single()
        val tools = toolsMeasurable.measure(
            if (constraints.hasBoundedWidth) {
                // With everything folded the tools still need ⋮ and the end, which the label leaves them before its
                // readable width
                val narrowest = toolsMeasurable.minIntrinsicWidth(constraints.maxHeight)
                val room = (constraints.maxWidth - kept).coerceAtLeast(narrowest)
                loose.copy(maxWidth = room.coerceAtMost(constraints.maxWidth))
            } else {
                loose
            },
        )
        val labelPlaceable = labelMeasurable?.measure(
            if (constraints.hasBoundedWidth) {
                loose.copy(maxWidth = (constraints.maxWidth - tools.width - gap).coerceAtLeast(0))
            } else {
                loose
            },
        )
        val content = (labelPlaceable?.let { it.width + gap } ?: 0) + tools.width
        val width = if (constraints.hasBoundedWidth) {
            content.coerceIn(constraints.minWidth, constraints.maxWidth)
        } else {
            content.coerceAtLeast(constraints.minWidth)
        }
        val height = maxOf(
            labelPlaceable?.height ?: 0,
            tools.height,
        ).coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            labelPlaceable?.placeRelative(0, (height - labelPlaceable.height) / 2)
            tools.placeRelative(width - tools.width, (height - tools.height) / 2)
        }
    }
}
