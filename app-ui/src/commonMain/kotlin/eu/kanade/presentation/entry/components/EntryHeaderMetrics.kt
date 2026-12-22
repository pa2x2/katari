package eu.kanade.presentation.entry.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val PortraitMaxWidth = 132.dp
private val WideMaxWidth = 160.dp

private const val PORTRAIT_SHARE = 0.35f
private const val WIDE_SHARE = 0.42f

/**
 * Width of the cover beside the title in an entry's header, set on the first item of their row. In a narrow pane the
 * cover shrinks to a share of the row, so a long word of the title still fits on one line. [wide] is a landscape cover,
 * such as a video thumbnail.
 */
internal fun Modifier.entryHeaderCoverWidth(wide: Boolean): Modifier = layout { measurable, constraints ->
    val share = (constraints.maxWidth * if (wide) WIDE_SHARE else PORTRAIT_SHARE).roundToInt()
    val width = (if (wide) WideMaxWidth else PortraitMaxWidth).roundToPx().coerceAtMost(share)
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = width))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}
