package app.katari.core.image.decode

import androidx.compose.ui.unit.IntRect
import app.katari.core.image.PlatformBitmap

/**
 * The part of these pixels inside their plain borders, as the decoder's rule for cropping borders finds them: all of
 * them when they have none.
 */
expect fun PlatformBitmap.contentBounds(): IntRect
