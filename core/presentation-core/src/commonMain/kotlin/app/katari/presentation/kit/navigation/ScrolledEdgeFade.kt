package app.katari.presentation.kit.navigation

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Fades each edge of content scrolled by [state] along [orientation] that more content is hidden past, over [fade], so
 * the item cut there reads as one of several to scroll to rather than a clipped one, such as a row of tabs or the
 * destinations of a sidebar in a short window.
 */
internal fun Modifier.fadeScrolledEdges(
    state: ScrollableState,
    orientation: Orientation,
    fade: Dp = ScrolledEdgeFade,
): Modifier = this
    // Offscreen, so the fade takes away the content's own pixels rather than darkening what lies behind it
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val length = fade.toPx()
        val horizontal = orientation == Orientation.Horizontal
        // A row scrolls from its start, which is the right edge in a right-to-left layout
        val reversed = horizontal && layoutDirection == LayoutDirection.Rtl
        val leadingHidden = if (reversed) state.canScrollForward else state.canScrollBackward
        val trailingHidden = if (reversed) state.canScrollBackward else state.canScrollForward
        val extent = if (horizontal) size.width else size.height
        fun gradient(colors: List<Color>, from: Float) = if (horizontal) {
            Brush.horizontalGradient(colors, startX = from, endX = from + length)
        } else {
            Brush.verticalGradient(colors, startY = from, endY = from + length)
        }
        val band = if (horizontal) Size(length, size.height) else Size(size.width, length)
        if (leadingHidden) {
            drawRect(
                brush = gradient(listOf(Color.Transparent, Color.Black), 0f),
                size = band,
                blendMode = BlendMode.DstIn,
            )
        }
        if (trailingHidden) {
            val from = extent - length
            drawRect(
                brush = gradient(listOf(Color.Black, Color.Transparent), from),
                topLeft = if (horizontal) Offset(from, 0f) else Offset(0f, from),
                size = band,
                blendMode = BlendMode.DstIn,
            )
        }
    }

/** How far a row fades at an edge more of it is hidden past, such as a row of tabs or chips. */
internal val ScrolledEdgeFade = 40.dp
