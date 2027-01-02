package app.katari.core.image.encode

import android.graphics.Bitmap
import java.io.OutputStream

actual fun writeLossy(width: Int, height: Int, argb: IntArray, quality: Int, output: OutputStream) {
    val format = if (fitsWebp(width, height)) {
        Bitmap.CompressFormat.WEBP_LOSSY
    } else {
        Bitmap.CompressFormat.PNG
    }
    compress(width, height, argb, format, quality, output)
}

actual fun writeJpeg(width: Int, height: Int, argb: IntArray, quality: Int, output: OutputStream) =
    compress(width, height, argb, Bitmap.CompressFormat.JPEG, quality, output)

// PNG ignores the quality
actual fun writeLossless(width: Int, height: Int, argb: IntArray, output: OutputStream) =
    compress(width, height, argb, Bitmap.CompressFormat.PNG, quality = 100, output)

private fun compress(
    width: Int,
    height: Int,
    argb: IntArray,
    format: Bitmap.CompressFormat,
    quality: Int,
    output: OutputStream,
) {
    val bitmap = Bitmap.createBitmap(argb, width, height, Bitmap.Config.ARGB_8888)
    try {
        check(bitmap.compress(format, quality, output)) { "$format of $width×$height not written" }
    } finally {
        bitmap.recycle()
    }
}
