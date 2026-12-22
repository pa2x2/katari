package app.katari.entry.interactions.manga.reader.image.tiles

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.asImageBitmap
import app.katari.core.image.copyRegion
import app.katari.core.image.pixelHeight
import app.katari.core.image.pixelWidth
import kotlin.math.ceil
import kotlin.math.floor

/**
 * A decoded tile, kept as the platform bitmap to free it and as the bitmap Compose draws. Its pixels hold [covered], in
 * the image's own pixels: the tile's region and, where the image goes on, an [APRON_TEXELS] wide border of its
 * neighbours, so scaling it up reads past its edges what the neighbouring tile shows rather than a repeated edge.
 */
internal class DecodedTile(val pixels: PlatformBitmap, val covered: Rect) {
    val image: ImageBitmap = pixels.asImageBitmap()
}

/**
 * The tile of the image's [region] with its apron, cut from these decoded pixels, which cover [covered] in the image's
 * own pixels. The tile is a copy, so that what goes to the GPU stays within the size of a texture.
 */
internal fun PlatformBitmap.decodedTile(region: IntRect, covered: Rect): DecodedTile {
    val pixelsPerUnitX = pixelWidth / covered.width
    val pixelsPerUnitY = pixelHeight / covered.height
    val copied = IntRect(
        left = maxOf(0, floor((region.left - covered.left) * pixelsPerUnitX).toInt() - APRON_TEXELS),
        top = maxOf(0, floor((region.top - covered.top) * pixelsPerUnitY).toInt() - APRON_TEXELS),
        right = minOf(pixelWidth, ceil((region.right - covered.left) * pixelsPerUnitX).toInt() + APRON_TEXELS),
        bottom = minOf(pixelHeight, ceil((region.bottom - covered.top) * pixelsPerUnitY).toInt() + APRON_TEXELS),
    )
    val tileCovered = Rect(
        left = covered.left + copied.left / pixelsPerUnitX,
        top = covered.top + copied.top / pixelsPerUnitY,
        right = covered.left + copied.right / pixelsPerUnitX,
        bottom = covered.top + copied.bottom / pixelsPerUnitY,
    )
    return DecodedTile(copyRegion(copied), tileCovered)
}

/**
 * The region of an image of [imageSize] to decode at 1/[sampleSize] of its resolution for tiles within this one to have
 * their aprons, in the image's own pixels. It starts and ends on multiples of [sampleSize], as a decoded pixel averages
 * that many from the region's corner on: tiles from different decodes then meet on the same decoded pixels.
 */
internal fun IntRect.withApron(sampleSize: Int, imageSize: IntSize): IntRect {
    val apron = APRON_TEXELS * sampleSize
    return IntRect(
        left = maxOf(0, left - apron) / sampleSize * sampleSize,
        top = maxOf(0, top - apron) / sampleSize * sampleSize,
        right = minOf(imageSize.width, (right + apron + sampleSize - 1) / sampleSize * sampleSize),
        bottom = minOf(imageSize.height, (bottom + apron + sampleSize - 1) / sampleSize * sampleSize),
    )
}

/** The decoded pixels a tile holds beyond its region on each side, as many as a scaling filter reads past a pixel. */
private const val APRON_TEXELS = 2
