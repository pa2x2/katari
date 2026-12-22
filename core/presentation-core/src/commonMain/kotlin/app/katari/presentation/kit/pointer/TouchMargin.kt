package app.katari.presentation.kit.pointer

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset

/**
 * Reaches [horizontal] and [vertical] past what the content takes in its row on each side, so something drawn small,
 * such as a colour swatch, can be pressed around its edges too. What follows gets that much more room: a click, and
 * then a padding of the same size around what is drawn.
 */
internal fun Modifier.touchMargin(horizontal: Dp, vertical: Dp): Modifier = layout { measurable, constraints ->
    val sides = horizontal.roundToPx()
    val ends = vertical.roundToPx()
    val placeable = measurable.measure(constraints.offset(sides * 2, ends * 2))
    layout(placeable.width - sides * 2, placeable.height - ends * 2) { placeable.place(-sides, -ends) }
}
