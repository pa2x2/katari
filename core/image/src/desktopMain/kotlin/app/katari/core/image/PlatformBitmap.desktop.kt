package app.katari.core.image

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.unit.IntRect
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import java.nio.ByteBuffer
import java.nio.ByteOrder

actual class PlatformBitmap internal constructor(val skia: Bitmap)

actual val PlatformBitmap.pixelWidth: Int get() = skia.width

actual val PlatformBitmap.pixelHeight: Int get() = skia.height

actual val PlatformBitmap.byteCount: Long get() = skia.rowBytes.toLong() * skia.height

actual fun PlatformBitmap.argbPixel(x: Int, y: Int): Int = skia.getColor(x, y)

/** Unpremultiplied BGRA bytes in little-endian order are ARGB ints. */
actual fun PlatformBitmap.argbPixels(): IntArray {
    val info = ImageInfo(skia.width, skia.height, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL)
    val bytes = checkNotNull(skia.readPixels(info, info.minRowBytes, 0, 0)) { "Pixels unreadable" }
    val pixels = IntArray(skia.width * skia.height)
    ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(pixels)
    return pixels
}

actual fun PlatformBitmap.release() = skia.close()

// Skia uploads a raster image when a frame first draws it, and Compose gives no way to do it sooner
actual fun PlatformBitmap.startUpload() = Unit

actual fun PlatformBitmap.asImageBitmap(): ImageBitmap = skia.asComposeImageBitmap()

actual fun PlatformBitmap.copyRegion(region: IntRect): PlatformBitmap {
    val info = skia.imageInfo.withWidthHeight(region.width, region.height)
    val pixels = checkNotNull(skia.readPixels(info, info.minRowBytes, region.left, region.top)) { "$region unreadable" }
    val copy = Bitmap()
    check(copy.installPixels(info, pixels, info.minRowBytes)) { "$region could not be copied" }
    copy.setImmutable()
    return PlatformBitmap(copy)
}

actual fun stackedBitmap(parts: List<PlatformBitmap>): PlatformBitmap {
    val first = parts.first().skia
    require(parts.all { it.skia.width == first.width }) { "Stacked bitmaps differ in width" }
    val info = first.imageInfo.withWidthHeight(first.width, parts.sumOf { it.skia.height })
    val pixels = ByteArray(info.minRowBytes * info.height)
    var offset = 0
    parts.forEach { part ->
        val partInfo = info.withWidthHeight(first.width, part.skia.height)
        val rows = checkNotNull(part.skia.readPixels(partInfo, partInfo.minRowBytes, 0, 0)) { "Part unreadable" }
        rows.copyInto(pixels, offset)
        offset += rows.size
    }
    val stacked = Bitmap()
    check(stacked.installPixels(info, pixels, info.minRowBytes)) { "Parts could not be stacked" }
    stacked.setImmutable()
    return PlatformBitmap(stacked)
}
