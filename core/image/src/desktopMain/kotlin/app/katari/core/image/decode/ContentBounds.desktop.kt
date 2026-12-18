package app.katari.core.image.decode

import androidx.compose.ui.unit.IntRect
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.SkiaPixelTarget
import tachiyomi.decoder.ImageDecoder

actual fun PlatformBitmap.contentBounds(): IntRect =
    ImageDecoder.findBorders(SkiaPixelTarget(skia))?.let { IntRect(it.left, it.top, it.right, it.bottom) }
        ?: IntRect(0, 0, skia.width, skia.height)
