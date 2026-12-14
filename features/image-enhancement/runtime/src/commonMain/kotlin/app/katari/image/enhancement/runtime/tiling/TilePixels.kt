package app.katari.image.enhancement.runtime.tiling

import app.katari.model.image.ArgbPixels

/** Copies [tile] into these [width]-wide [values] with its top left corner at [x], [y]. */
internal fun IntArray.paste(width: Int, tile: ArgbPixels, x: Int, y: Int) {
    for (row in 0 until tile.height) {
        System.arraycopy(tile.values, row * tile.width, this, (y + row) * width + x, tile.width)
    }
}

/** Replaces each pixel by its luma in every channel, so a grey image comes out without a model's colour tints. */
internal fun IntArray.toGrey() {
    for (index in indices) {
        val pixel = this[index]
        val luma =
            (299 * ((pixel shr 16) and 0xFF) + 587 * ((pixel shr 8) and 0xFF) + 114 * (pixel and 0xFF) + 500) / 1000
        this[index] = (pixel and 0xFF000000.toInt()) or (luma shl 16) or (luma shl 8) or luma
    }
}
