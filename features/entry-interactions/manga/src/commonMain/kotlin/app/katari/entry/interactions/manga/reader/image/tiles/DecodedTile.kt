package app.katari.entry.interactions.manga.reader.image.tiles

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.asImageBitmap

/**
 * A decoded tile, kept as the platform bitmap to free it and as the bitmap Compose draws. Its pixels hold [covered], in
 * the image's own pixels: the tile's region and, where the image goes on, an [APRON_TEXELS] wide border of its
 * neighbours, so scaling it up reads past its edges what the neighbouring tile shows rather than a repeated edge.
 */
internal class DecodedTile(val pixels: PlatformBitmap, val covered: Rect) {
    val image: ImageBitmap = pixels.asImageBitmap()
}

/** The decoded pixels a tile holds beyond its region on each side, as many as a scaling filter reads past a pixel. */
internal const val APRON_TEXELS = 2

/** The tile's region with its apron, in the image's own pixels, which a coarse tile's decoded pixel spans several of. */
internal fun PageTile.withApron(imageSize: IntSize): IntRect {
    val apron = APRON_TEXELS * sampleSize
    return IntRect(
        maxOf(0, region.left - apron),
        maxOf(0, region.top - apron),
        minOf(imageSize.width, region.right + apron),
        minOf(imageSize.height, region.bottom + apron),
    )
}
