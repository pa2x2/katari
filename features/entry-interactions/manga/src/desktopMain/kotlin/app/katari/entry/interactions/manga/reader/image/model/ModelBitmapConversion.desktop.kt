package app.katari.entry.interactions.manga.reader.image.model

import app.katari.core.image.PlatformBitmap
import app.katari.core.image.argbPixels
import app.katari.core.image.pixelHeight
import app.katari.core.image.pixelWidth
import app.katari.core.image.release
import app.katari.model.image.ArgbPixels
import app.katari.model.image.ModelBitmap
import app.katari.model.image.toModelBitmap

/** Copies the pixels out of Skia's bitmap, which is freed at once rather than waiting for collection. */
internal actual fun PlatformBitmap.toModelBitmap(): ModelBitmap = try {
    ArgbPixels(pixelWidth, pixelHeight, argbPixels()).toModelBitmap()
} finally {
    release()
}
