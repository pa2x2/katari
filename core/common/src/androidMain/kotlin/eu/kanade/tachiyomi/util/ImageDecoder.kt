package eu.kanade.tachiyomi.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.Rect
import java.io.IOException
import java.io.InputStream
import tachiyomi.decoder.ImageDecoder as AppImageDecoder

/**
 * Decodes images with the app's own decoder, for sources that change a page's picture, such as putting a scrambled one
 * back in order. It reads AVIF, HEIF and JPEG XL on every device, where Android's [BitmapFactory] reads them only on
 * some versions or not at all, besides the formats Android always reads.
 */
object ImageDecoder {

    /**
     * Decodes an image, or the first frame of an animated one. Blocks, and can be called from several threads.
     *
     * @param stream the encoded image, read to its end and left open.
     * @return a new sRGB [Bitmap.Config.ARGB_8888] bitmap, which the caller recycles.
     * @throws IOException if the image can't be decoded.
     */
    fun decode(stream: InputStream): Bitmap {
        val data = stream.readBytes()
        return decodeWithApp(data) ?: decodeWithAndroid(data) ?: throw IOException("The image can't be decoded")
    }

    private fun decodeWithApp(data: ByteArray): Bitmap? {
        val decoder = AppImageDecoder.newInstance(data.inputStream()) ?: return null
        return try {
            decoder.decode(Rect(0, 0, decoder.width, decoder.height))
        } finally {
            decoder.recycle()
        }
    }

    /** For GIF and animated AVIF, which the app's decoder doesn't open. */
    private fun decodeWithAndroid(data: ByteArray): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
            inMutable = true
        }
        val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size, options) ?: return null
        if (bitmap.config == Bitmap.Config.ARGB_8888) return bitmap
        // Android keeps an image of more than 8 bits a channel in a deeper config, whichever one it was asked for
        return bitmap.copy(Bitmap.Config.ARGB_8888, true).also { bitmap.recycle() }
    }
}
