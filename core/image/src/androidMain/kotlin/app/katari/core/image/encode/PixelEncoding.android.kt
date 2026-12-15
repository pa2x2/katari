package app.katari.core.image.encode

import android.graphics.Bitmap
import android.os.Build
import java.io.OutputStream

actual fun writeLossy(width: Int, height: Int, argb: IntArray, quality: Int, output: OutputStream) {
    // Android 10 writes lossy WebP only through the format deprecated in Android 11
    val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && fitsWebp(width, height)) {
        Bitmap.CompressFormat.WEBP_LOSSY
    } else {
        Bitmap.CompressFormat.PNG
    }
    compress(width, height, argb, format, quality, output)
}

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
