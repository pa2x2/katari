package app.katari.image.enhancement.runtime.tiling

import app.katari.model.image.ImageRect
import app.katari.model.image.ImageSize

/**
 * Full-width bands of source rows, enhanced and stored one at a time so that a tall strip never needs one bitmap of its
 * whole output, each cut into tiles of [tileEdge] pixels a side.
 */
internal fun bands(size: ImageSize, scale: Int): List<ImageRect> {
    val edge = tileEdge(scale)
    val outputPixelsPerRow = size.width.toLong() * scale * scale
    val tileRowsPerBand = (BAND_OUTPUT_PIXELS / (outputPixelsPerRow * edge)).toInt().coerceIn(1, MAX_TILE_ROWS)
    val bandRows = tileRowsPerBand * edge
    return (0 until size.height step bandRows).map { top ->
        ImageRect(0, top, size.width, minOf(top + bandRows, size.height))
    }
}

internal fun ImageRect.tiles(scale: Int): List<ImageRect> {
    val edge = tileEdge(scale)
    return (top until bottom step edge).flatMap { y ->
        (left until right step edge).map { x ->
            ImageRect(x, y, minOf(x + edge, right), minOf(y + edge, bottom))
        }
    }
}

/**
 * A net's last layers work at its output size, so a tile's memory follows its output: on 448 px tiles a ×4 ESRGAN got
 * the app killed on a Pixel 6a, while on 224 px tiles it held 1.5 GB of native memory, below waifu2x's 1.8 GB at ×2.
 */
private fun tileEdge(scale: Int): Int = minOf(TILE_EDGE, OUTPUT_TILE_EDGE / scale)

/**
 * Larger tiles run faster per pixel on phone CPUs (a 512 px tile took 0.78 s where four 256 px tiles took 1.16 s on a
 * Pixel 6a) but hold more memory, on the GPU too.
 */
private const val TILE_EDGE = 448
private const val OUTPUT_TILE_EDGE = 2 * TILE_EDGE

/** About 64 MB of ARGB output per band. */
private const val BAND_OUTPUT_PIXELS = 16L * 1024 * 1024
private const val MAX_TILE_ROWS = 4
