package app.katari.core.image.encode

import java.io.OutputStream

/**
 * Writes [width]×[height] opaque [argb] pixels, row by row, to [output] as lossy WebP at [quality] from 0 to 100, or as
 * PNG where the platform has no lossy WebP encoder.
 */
expect fun writeLossy(width: Int, height: Int, argb: IntArray, quality: Int, output: OutputStream)

/** Writes [width]×[height] [argb] pixels, row by row, to [output] as PNG. */
expect fun writeLossless(width: Int, height: Int, argb: IntArray, output: OutputStream)
