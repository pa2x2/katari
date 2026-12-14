package app.katari.image.enhancement.runtime.tiling

import app.katari.model.image.ImageRect
import app.katari.model.image.ImageSize

/**
 * Full-width bands of source rows, enhanced and stored one at a time so that a tall strip never needs one bitmap of its
 * whole output, each cut into tiles of at most [TILE_EDGE] pixels a side.
 */
internal fun bands(size: ImageSize, scale: Int): List<ImageRect> {
    val outputPixelsPerRow = size.width.toLong() * scale * scale
    val tileRowsPerBand = (BAND_OUTPUT_PIXELS / (outputPixelsPerRow * TILE_EDGE)).toInt().coerceIn(1, MAX_TILE_ROWS)
    val bandRows = tileRowsPerBand * TILE_EDGE
    return (0 until size.height step bandRows).map { top ->
        ImageRect(0, top, size.width, minOf(top + bandRows, size.height))
    }
}

internal fun ImageRect.tiles(): List<ImageRect> = (top until bottom step TILE_EDGE).flatMap { y ->
    (left until right step TILE_EDGE).map { x ->
        ImageRect(x, y, minOf(x + TILE_EDGE, right), minOf(y + TILE_EDGE, bottom))
    }
}

/**
 * Larger tiles run faster per pixel on phone CPUs (a 512 px tile took 0.78 s where four 256 px tiles took 1.16 s on a
 * Pixel 6a) but hold more memory, on the GPU too.
 */
private const val TILE_EDGE = 448

/** About 64 MB of ARGB output per band. */
private const val BAND_OUTPUT_PIXELS = 16L * 1024 * 1024
private const val MAX_TILE_ROWS = 4
