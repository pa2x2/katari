package eu.kanade.tachiyomi.data.coil

import android.graphics.Bitmap
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.draw.HardwareBitmapLimit
import coil3.Image
import coil3.asImage
import coil3.request.Options
import coil3.request.bitmapConfig

internal actual fun PlatformBitmap.toCoilImage(options: Options): Image {
    if (options.bitmapConfig == Bitmap.Config.HARDWARE && HardwareBitmapLimit.allows(this)) {
        val hardware = copy(Bitmap.Config.HARDWARE, false)
        if (hardware != null) {
            recycle()
            return hardware.asImage()
        }
    }
    return asImage()
}
