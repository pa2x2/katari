package app.katari.core.image.draw

import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.hardware.HardwareBuffer
import android.media.ImageReader
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.katari.core.image.PlatformBitmap

actual val concurrentBitmapRenders: Int = 1

actual fun drawBitmap(width: Int, height: Int, draw: DrawScope.() -> Unit): PlatformBitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    try {
        val size = Size(width.toFloat(), height.toFloat())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(android.graphics.Canvas(bitmap)), size, draw)
    } catch (e: Throwable) {
        bitmap.recycle()
        throw e
    }
    // Starts uploading it to the GPU on the render thread, before it is first drawn
    bitmap.prepareToDraw()
    return bitmap
}

// Drawn by the app's render thread on the GPU into a buffer the bitmap then wraps, so its pixels are never copied
// through the CPU
actual fun renderBitmap(width: Int, height: Int, effect: RenderEffect?, draw: DrawScope.() -> Unit): PlatformBitmap {
    val node = RenderNode("renderBitmap")
    val reader = ImageReader.newInstance(
        width,
        height,
        PixelFormat.RGBA_8888,
        1,
        HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT,
    )
    val renderer = HardwareRenderer()
    try {
        node.setPosition(0, 0, width, height)
        if (effect != null) node.setRenderEffect(effect.asAndroidRenderEffect())
        val canvas = node.beginRecording(width, height)
        try {
            val size = Size(width.toFloat(), height.toFloat())
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(canvas), size, draw)
        } finally {
            node.endRecording()
        }
        renderer.setSurface(reader.surface)
        renderer.setContentRoot(node)
        renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
        return checkNotNull(reader.acquireNextImage()) { "Nothing rendered" }.use { image ->
            checkNotNull(image.hardwareBuffer).use { buffer ->
                checkNotNull(Bitmap.wrapHardwareBuffer(buffer, ColorSpace.get(ColorSpace.Named.SRGB))) {
                    "Rendered pixels unwrappable"
                }
            }
        }
    } finally {
        renderer.destroy()
        reader.close()
        node.discardDisplayList()
    }
}
