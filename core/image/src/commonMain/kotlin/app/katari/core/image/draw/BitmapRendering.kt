package app.katari.core.image.draw

import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import app.katari.core.image.PlatformBitmap

/**
 * Renders [draw] into a new bitmap of [width] by [height] pixels, through [effect] when it is given, and waits until it
 * is done. One unit of the draw scope is a pixel of the bitmap. The bitmap is not drawn into again; on Android it
 * stays on the GPU, so it can't be read back or drawn onto a software canvas.
 */
expect fun renderBitmap(width: Int, height: Int, effect: RenderEffect?, draw: DrawScope.() -> Unit): PlatformBitmap

/**
 * How many [renderBitmap] calls are worth running at once: Android draws every one on the app's single render thread,
 * the desktop draws each on the thread that calls it.
 */
expect val concurrentBitmapRenders: Int
