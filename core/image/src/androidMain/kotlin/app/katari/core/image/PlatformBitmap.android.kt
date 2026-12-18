package app.katari.core.image

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.graphics.asImageBitmap as asComposeImageBitmap

actual typealias PlatformBitmap = Bitmap

actual val PlatformBitmap.pixelWidth: Int get() = width

actual val PlatformBitmap.pixelHeight: Int get() = height

actual val PlatformBitmap.byteCount: Long get() = allocationByteCount.toLong()

actual fun PlatformBitmap.argbPixel(x: Int, y: Int): Int = getPixel(x, y)

actual fun PlatformBitmap.argbPixels(): IntArray =
    IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

actual fun PlatformBitmap.release() = recycle()

actual fun PlatformBitmap.startUpload() = prepareToDraw()

actual fun PlatformBitmap.asImageBitmap(): ImageBitmap = asComposeImageBitmap()

actual fun PlatformBitmap.copyRegion(region: IntRect): PlatformBitmap {
    // createBitmap may return this bitmap itself, which the caller releases on its own
    val pixels = Bitmap.createBitmap(this, region.left, region.top, region.width, region.height)
    if (pixels !== this) return pixels
    return checkNotNull(copy(config ?: Bitmap.Config.ARGB_8888, false))
}

actual fun stackedBitmap(parts: List<PlatformBitmap>): PlatformBitmap {
    val first = parts.first()
    require(parts.all { it.width == first.width }) { "Stacked bitmaps differ in width" }
    val stacked = Bitmap.createBitmap(first.width, parts.sumOf { it.height }, first.config ?: Bitmap.Config.ARGB_8888)
    val canvas = Canvas(stacked)
    var top = 0
    parts.forEach { part ->
        canvas.drawBitmap(part, 0f, top.toFloat(), null)
        top += part.height
    }
    stacked.prepareToDraw()
    return stacked
}
