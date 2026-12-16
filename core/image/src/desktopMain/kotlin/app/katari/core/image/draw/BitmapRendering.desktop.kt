package app.katari.core.image.draw

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.skiaImageFilter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.katari.core.image.PlatformBitmap
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Surface

actual val concurrentBitmapRenders: Int = Runtime.getRuntime().availableProcessors()

actual fun drawBitmap(width: Int, height: Int, draw: DrawScope.() -> Unit): PlatformBitmap =
    renderBitmap(width, height, effect = null, draw)

actual fun renderBitmap(width: Int, height: Int, effect: RenderEffect?, draw: DrawScope.() -> Unit): PlatformBitmap {
    val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
    val bitmap = Bitmap()
    check(bitmap.allocPixels(info)) { "No memory for $width × $height pixels" }
    try {
        Surface.makeRasterDirect(checkNotNull(bitmap.peekPixels())).use { surface ->
            val canvas = surface.canvas
            val layer = effect?.let { Paint().apply { imageFilter = it.skiaImageFilter } }
            if (layer != null) canvas.saveLayer(null, layer)
            CanvasDrawScope().draw(
                Density(1f),
                LayoutDirection.Ltr,
                canvas.asComposeCanvas(),
                Size(width.toFloat(), height.toFloat()),
                draw,
            )
            if (layer != null) canvas.restore()
            layer?.close()
        }
    } catch (e: Throwable) {
        bitmap.close()
        throw e
    }
    bitmap.setImmutable()
    return PlatformBitmap(bitmap)
}
