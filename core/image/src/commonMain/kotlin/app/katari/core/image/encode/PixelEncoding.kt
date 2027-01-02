package app.katari.core.image.encode

import java.io.OutputStream

/**
 * Writes [width]×[height] opaque [argb] pixels, row by row, to [output] as lossy WebP at [quality] from 0 to 100, or as
 * PNG where the platform has no lossy WebP encoder or WebP can't hold that size.
 */
expect fun writeLossy(width: Int, height: Int, argb: IntArray, quality: Int, output: OutputStream)

/** Whether WebP, whose sides are at most 16,383 pixels, can hold a [width]×[height] image. */
internal fun fitsWebp(width: Int, height: Int): Boolean = width <= WEBP_MAX_SIDE && height <= WEBP_MAX_SIDE

private const val WEBP_MAX_SIDE = 16383

/** Writes [width]×[height] opaque [argb] pixels, row by row, to [output] as JPEG at [quality] from 0 to 100. */
expect fun writeJpeg(width: Int, height: Int, argb: IntArray, quality: Int, output: OutputStream)

/** Writes [width]×[height] [argb] pixels, row by row, to [output] as PNG. */
expect fun writeLossless(width: Int, height: Int, argb: IntArray, output: OutputStream)
