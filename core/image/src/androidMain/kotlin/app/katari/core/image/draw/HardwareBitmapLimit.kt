package app.katari.core.image.draw

import android.graphics.Bitmap
import eu.kanade.tachiyomi.util.system.GLUtil

/** The largest side a bitmap may have to be drawn as a hardware bitmap, which the GPU holds as one texture. */
object HardwareBitmapLimit {
    /** Follows the user's hardware bitmap threshold setting once the app has started. */
    var threshold: Int = GLUtil.SAFE_TEXTURE_LIMIT

    fun allows(bitmap: Bitmap): Boolean = maxOf(bitmap.width, bitmap.height) <= threshold
}
