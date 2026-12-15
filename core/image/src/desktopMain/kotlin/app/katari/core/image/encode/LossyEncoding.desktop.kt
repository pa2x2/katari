package app.katari.core.image.encode

import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** ARGB ints written in little-endian order are unpremultiplied BGRA bytes. */
actual fun writeLossy(width: Int, height: Int, argb: IntArray, quality: Int, output: OutputStream) {
    val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL)
    val bytes = ByteBuffer.allocate(argb.size * Int.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
    bytes.asIntBuffer().put(argb)
    Image.makeRaster(info, bytes.array(), info.minRowBytes).use { image ->
        val webp = checkNotNull(image.encodeToData(EncodedImageFormat.WEBP, quality)) {
            "WebP of $width×$height not written"
        }
        output.write(webp.bytes)
    }
}
