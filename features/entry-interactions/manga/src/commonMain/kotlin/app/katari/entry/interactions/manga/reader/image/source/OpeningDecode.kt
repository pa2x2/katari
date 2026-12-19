package app.katari.entry.interactions.manga.reader.image.source

import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.argbPixel
import app.katari.core.image.decode.ImageRegionDecoder
import app.katari.core.image.decode.contentBounds
import app.katari.core.image.pixelHeight
import app.katari.core.image.pixelWidth
import kotlin.math.floor

/**
 * The whole page file of [fileSize] decoded as the page opened, each of its [pixels] [sampleSize] file pixels across,
 * which what opening reads from the page's pixels shares and its first render then starts from.
 */
internal class OpeningDecode(val pixels: PlatformBitmap, val sampleSize: Int, val fileSize: IntSize) {
    /** The ARGB of the file pixel at ([x], [y]), as decoded: a point beyond an edge reads the nearest one. */
    fun argbAt(x: Float, y: Float): Int = pixels.argbPixel(
        floor(x / sampleSize).toInt().coerceIn(0, pixels.pixelWidth - 1),
        floor(y / sampleSize).toInt().coerceIn(0, pixels.pixelHeight - 1),
    )

    /** The part of the file inside its plain borders, widened to whole decoded pixels; all of it when it has none. */
    fun contentBounds(): IntRect {
        val found = pixels.contentBounds()
        val bounds = IntRect(
            left = found.left * sampleSize,
            top = found.top * sampleSize,
            right = minOf(found.right * sampleSize, fileSize.width),
            bottom = minOf(found.bottom * sampleSize, fileSize.height),
        )
        return if (bounds.isEmpty) IntRect(0, 0, fileSize.width, fileSize.height) else bounds
    }
}

/**
 * What a still page reads from its own pixels as it opens. They are decoded whole once, by [decodeWhole], and its first
 * render starts from that decode rather than decoding again. [cropBorders] crops the plain borders found in them.
 */
internal class PageOpening(
    val cropBorders: Boolean,
    val decodeWhole: suspend (ImageRegionDecoder) -> OpeningDecode?,
)
