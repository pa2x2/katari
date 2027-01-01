package app.katari.presentation.kit.content

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.LayoutDirection

/**
 * Draws [block], written for a left-to-right layout, from the start edge in either direction, such as a bar that fills
 * up or a chart whose days follow each other. Text in it would come out mirrored: draw it outside, at [fromStart].
 */
fun DrawScope.drawFromStart(block: DrawScope.() -> Unit) {
    if (layoutDirection == LayoutDirection.Rtl) scale(scaleX = -1f, scaleY = 1f, block = block) else block()
}

/** As [drawFromStart], for all that is drawn from here on in this chain of modifiers. */
fun Modifier.drawnFromStart(): Modifier = drawWithContent { drawFromStart { this@drawWithContent.drawContent() } }

/** The top left corner of something [width] wide that stands [x] from the start edge of the drawing and [y] down. */
fun DrawScope.fromStart(x: Float, y: Float, width: Float): Offset =
    Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - x - width else x, y)
