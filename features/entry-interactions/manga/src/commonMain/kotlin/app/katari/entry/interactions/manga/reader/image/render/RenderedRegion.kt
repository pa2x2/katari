package app.katari.entry.interactions.manga.reader.image.render

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.asImageBitmap

/**
 * [shown], a rectangle of a rendered page in its pixels. [pixels] start at [pixelsOrigin] and hold a pixel more on each
 * side where the page goes on, which sharpening read as the rectangle's neighbours and drawing leaves out.
 */
internal class RenderedRegion(val pixels: PlatformBitmap, val shown: IntRect, val pixelsOrigin: IntOffset) {
    val image: ImageBitmap = pixels.asImageBitmap()
}
