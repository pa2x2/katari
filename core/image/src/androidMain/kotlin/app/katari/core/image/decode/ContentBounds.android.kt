package app.katari.core.image.decode

import androidx.compose.ui.unit.IntRect
import app.katari.core.image.PlatformBitmap
import tachiyomi.decoder.ImageDecoder

actual fun PlatformBitmap.contentBounds(): IntRect =
    ImageDecoder.findBorders(this)?.let { IntRect(it.left, it.top, it.right, it.bottom) }
        ?: IntRect(0, 0, width, height)
