package app.katari.model.image

import android.graphics.Bitmap

actual typealias ModelBitmap = Bitmap

actual fun ArgbPixels.toModelBitmap(): ModelBitmap =
    Bitmap.createBitmap(values, width, height, Bitmap.Config.ARGB_8888)

actual fun ModelBitmap.release() = recycle()

/** Reads a software copy when the bitmap lives in graphics memory, whose pixels can't be read directly. */
actual fun ModelBitmap.readPixels(): ArgbPixels {
    val source = if (config == Bitmap.Config.HARDWARE) copy(Bitmap.Config.ARGB_8888, false) else this
    try {
        val values = IntArray(width * height)
        source.getPixels(values, 0, width, 0, 0, width, height)
        return ArgbPixels(width, height, values)
    } finally {
        if (source !== this) source.recycle()
    }
}
