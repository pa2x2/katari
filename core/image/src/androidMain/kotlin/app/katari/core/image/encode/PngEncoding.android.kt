package app.katari.core.image.encode

import android.graphics.Bitmap
import java.io.OutputStream

actual fun writePng(width: Int, height: Int, argb: IntArray, output: OutputStream) {
    val bitmap = Bitmap.createBitmap(argb, width, height, Bitmap.Config.ARGB_8888)
    try {
        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "PNG of $width×$height not written" }
    } finally {
        bitmap.recycle()
    }
}
