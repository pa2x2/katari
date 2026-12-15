package app.katari.entry.interactions.manga.reader.image.tiles

import androidx.compose.ui.unit.IntRect

/** One tile of the decoded image: [region] of it, in its own pixels, decoded at 1/[sampleSize] of its resolution. */
internal data class PageTile(val region: IntRect, val sampleSize: Int)

/**
 * The coarsest sample size, a power of two, that still gives at least one decoded pixel per screen pixel when an image
 * pixel covers [screenPixelsPerImagePixel] screen pixels.
 */
internal fun sampleSizeFor(screenPixelsPerImagePixel: Float): Int {
    if (screenPixelsPerImagePixel <= 0f) return MAX_SAMPLE_SIZE
    var sampleSize = 1
    while (sampleSize < MAX_SAMPLE_SIZE && (sampleSize * 2) * screenPixelsPerImagePixel <= 1f) sampleSize *= 2
    return sampleSize
}

/**
 * The density to decode an image shown at [screenPixelsPerImagePixel] from, out of the [shownDensity] it has: an
 * enhanced version's only while the image shows larger than its own pixels, as below that they already cover the screen.
 */
internal fun decodedDensity(shownDensity: Int, screenPixelsPerImagePixel: Float): Int =
    if (screenPixelsPerImagePixel > 1f) shownDensity else 1

private const val MAX_SAMPLE_SIZE = 32
