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
 * Draws [draw] into a new bitmap of [width] by [height] pixels on the calling thread, on the CPU. One unit of the draw
 * scope is a pixel of the bitmap, which can't be drawn into afterwards. For a draw that needs no shader, where waiting for
 * [renderBitmap] would cost more than drawing.
 */
expect fun drawBitmap(width: Int, height: Int, draw: DrawScope.() -> Unit): PlatformBitmap

/**
 * How many [renderBitmap] calls are worth running at once: Android draws every one on the app's single render thread,
 * the desktop draws each on the thread that calls it.
 */
expect val concurrentBitmapRenders: Int
