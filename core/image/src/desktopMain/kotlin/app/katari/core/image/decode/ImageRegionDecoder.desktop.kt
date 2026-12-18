package app.katari.core.image.decode

import androidx.compose.ui.unit.IntRect
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.SkiaPixelTarget
import tachiyomi.decoder.ImageDecoder
import tachiyomi.decoder.ImageRegion
import java.io.InputStream

actual class ImageRegionDecoder private constructor(private val decoder: ImageDecoder) : AutoCloseable {
    actual val width: Int get() = decoder.width

    actual val height: Int get() = decoder.height

    actual fun decode(region: IntRect, sampleSize: Int): PlatformBitmap? = decoder.decode(
        ImageRegion(region.left, region.top, region.right, region.bottom),
        sampleSize,
        SkiaPixelTarget.allocator,
    )?.toPlatformBitmap()

    actual override fun close() = decoder.recycle()

    actual companion object {
        actual fun open(stream: InputStream, displayProfile: ByteArray?): ImageRegionDecoder? =
            ImageDecoder.newInstance(stream, displayProfile = displayProfile)?.let(::ImageRegionDecoder)
    }
}
