package eu.kanade.presentation.entry.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val PortraitMaxWidth = 132.dp
private val WideMaxWidth = 160.dp

private const val PORTRAIT_SHARE = 0.35f
private const val WIDE_SHARE = 0.42f

/**
 * The least room an entry's header text has beside the cover, in pixels. It is counted in letters: a length as long as
 * the room itself, given in sp, hardly grows with Android's text size.
 */
internal fun Density.headerTextMinWidth(): Float = SmallestTitle.toPx() * MIN_ROOM_IN_TITLE_SIZES

private val SmallestTitle = 22.sp
private const val MIN_ROOM_IN_TITLE_SIZES = 7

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
