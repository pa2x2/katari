package app.katari.presentation.kit.dialog

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.button.shareOrStack
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.WindowWidth
import app.katari.presentation.kit.window.currentWindowLayout

/**
 * The buttons closing a dialog or sheet. [confirm] is the one filled button (red when destructive) and [dismiss] is
 * tonal; as a pair they share the width. A lone button takes all of it in a narrow window, and in a wider one keeps its
 * own width at the end. Where a label doesn't fit on one line in its half, as a long or translated one on a phone, the
 * pair stacks instead, each taking the whole width and [confirm] on top. [neutral] is a text button at the start, apart from the others, which then keep their own width at the end.
 * Where the three don't fit on one line, as in a narrow side sheet, [neutral] takes a line of its own above the others,
 * which share theirs again.
 */
@Composable
fun DialogActions(
    confirm: DialogAction?,
    modifier: Modifier = Modifier,
    dismiss: DialogAction? = null,
    neutral: DialogAction? = null,
) {
    DialogActions(confirm, modifier, dismiss, neutral, columns = 1, columnGap = 0.dp)
}

/**
 * [DialogActions] under content laid out in [columns] equal columns [columnGap] apart, such as a sheet opened as a wide
 * panel: the pair takes the last column's width at the end, so it lines up with what that column holds.
 */
@Composable
internal fun DialogActions(
    confirm: DialogAction?,
    modifier: Modifier,
    dismiss: DialogAction?,
    neutral: DialogAction?,
    columns: Int,
    columnGap: Dp,
) {
    val spacing = KatariTheme.spacing.s
    val loneAtEnd = columns == 1 && currentWindowLayout().width != WindowWidth.Compact
    Layout(
        content = {
            neutral?.let { ActionButton(it, ButtonStyle.Text) }
            dismiss?.let { ActionButton(it, ButtonStyle.Tonal) }
            confirm?.let { ActionButton(it, ButtonStyle.Filled) }
        },
        modifier = modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val width = constraints.maxWidth
        // A text button's label starts inside its own padding, so the button starts that much before the text above it
        val neutralInset = ButtonDefaults.TextButtonContentPadding.calculateLeftPadding(layoutDirection).roundToPx()
        val pairWidth = (width - columnGap.roundToPx() * (columns - 1)) / columns
        if (measurables.size == 1 && loneAtEnd) {
            val button = measurables.single().measure(constraints.copy(minWidth = 0))
            return@Layout layout(width, button.height) {
                button.placeRelative(if (neutral == null) width - button.width else -neutralInset, 0)
            }
        }
        if (neutral == null) {
            val pair = shareOrStack(measurables, pairWidth, gap)
            return@Layout layout(width, pair.height) { pair.place(this, width - pairWidth, 0) }
        }
        val neutralButton = measurables.first()
        val ends = measurables.drop(1)
        val wanted = measurables.sumOf { it.maxIntrinsicWidth(constraints.maxHeight) } + gap * (measurables.size - 1)
        if (wanted <= width) {
            val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0)) }
            val height = placeables.maxOf { it.height }
            layout(width, height) {
                placeables.first().placeRelative(-neutralInset, (height - placeables.first().height) / 2)
                var x = width
                placeables.drop(1).asReversed().forEach { placeable ->
                    x -= placeable.width
                    placeable.placeRelative(x, (height - placeable.height) / 2)
                    x -= gap
                }
            }
        } else {
            val neutralPlaceable = neutralButton.measure(constraints.copy(minWidth = 0, minHeight = 0))
            val pair = shareOrStack(ends, pairWidth, gap)
            val endsTop = if (ends.isEmpty()) 0 else neutralPlaceable.height + gap
            layout(width, endsTop + pair.height) {
                neutralPlaceable.placeRelative(-neutralInset, 0)
                pair.place(this, width - pairWidth, endsTop)
            }
        }
    }
}

@Composable
internal fun ActionButton(action: DialogAction, style: ButtonStyle, modifier: Modifier = Modifier) {
    Button(
        label = action.label,
        onClick = action.onClick,
        modifier = modifier,
        style = style,
        enabled = action.enabled,
        destructive = action.destructive,
        loading = action.loading,
    )
}
