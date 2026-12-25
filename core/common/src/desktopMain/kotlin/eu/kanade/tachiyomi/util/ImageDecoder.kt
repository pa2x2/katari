package eu.kanade.tachiyomi.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.IOException
import java.io.InputStream

/** Android's `ImageDecoder` over the extension host's [BitmapFactory], which reads the same formats on desktop. */
object ImageDecoder {

    fun decode(stream: InputStream): Bitmap {
        val data = stream.readBytes()
        val bitmap =
            BitmapFactory.decodeByteArray(data, 0, data.size) ?: throw IOException("The image can't be decoded")
        return if (bitmap.config == Bitmap.Config.ARGB_8888) {
            bitmap
        } else {
            bitmap.copy(Bitmap.Config.ARGB_8888, true)
        }
    }
}
