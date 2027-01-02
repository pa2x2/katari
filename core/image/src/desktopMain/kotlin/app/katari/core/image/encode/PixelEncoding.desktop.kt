package app.katari.core.image.encode

import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

actual fun writeLossy(width: Int, height: Int, argb: IntArray, quality: Int, output: OutputStream) = encode(
    width,
    height,
    argb,
    if (fitsWebp(width, height)) EncodedImageFormat.WEBP else EncodedImageFormat.PNG,
    quality,
    output,
)

actual fun writeJpeg(width: Int, height: Int, argb: IntArray, quality: Int, output: OutputStream) =
    encode(width, height, argb, EncodedImageFormat.JPEG, quality, output)

// PNG ignores the quality
actual fun writeLossless(width: Int, height: Int, argb: IntArray, output: OutputStream) =
    encode(width, height, argb, EncodedImageFormat.PNG, quality = 100, output)

/** ARGB ints written in little-endian order are unpremultiplied BGRA bytes. */
private fun encode(
    width: Int,
    height: Int,
    argb: IntArray,
    format: EncodedImageFormat,
    quality: Int,
    output: OutputStream,
) {
    val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL)
    val bytes = ByteBuffer.allocate(argb.size * Int.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
    bytes.asIntBuffer().put(argb)
    Image.makeRaster(info, bytes.array(), info.minRowBytes).use { image ->
        val encoded = checkNotNull(image.encodeToData(format, quality)) { "$format of $width×$height not written" }
        output.write(encoded.bytes)
    }
}
