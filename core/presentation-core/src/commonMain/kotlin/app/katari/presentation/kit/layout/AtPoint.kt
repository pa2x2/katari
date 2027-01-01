package app.katari.presentation.kit.layout

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.round

/**
 * Puts the content's top left corner at [point] of the box it is placed in, such as where the pointer clicked. It
 * takes the box's whole room, and stays at the point where an offset would count from the right in a language written
 * right to left.
 */
fun Modifier.atPoint(point: () -> Offset): Modifier = layout { measurable, constraints ->
    val content = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(constraints.maxWidth, constraints.maxHeight) { content.place(point().round()) }
}
