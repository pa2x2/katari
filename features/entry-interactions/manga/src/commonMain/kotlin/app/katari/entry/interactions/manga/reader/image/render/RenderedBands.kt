package app.katari.entry.interactions.manga.reader.image.render

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.copyRegion
import app.katari.core.image.pixelHeight
import app.katari.core.image.pixelWidth
import app.katari.entry.interactions.manga.reader.image.filter.PageFilters
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.layout.displayedSize
import app.katari.entry.interactions.manga.reader.image.tiles.APRON_TEXELS
import app.katari.entry.interactions.manga.reader.image.tiles.DecodedTile
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Renders this decoded page, all of an image of [imageSize] shown in [layout], at [renderedSize] through [filters], in
 * bands of about [BAND_BYTES] each so each takes about as long to upload.
 */
internal suspend fun PlatformBitmap.renderBands(
    imageSize: IntSize,
    layout: PageImageLayout,
    renderedSize: IntSize,
    filters: PageFilters,
): List<RenderedRegion> {
    val displayedSize = layout.displayedSize(imageSize)
    val renderer = PageRenderer(
        imageSize = imageSize,
        layout = layout,
        scaleX = renderedSize.width.toFloat() / displayedSize.width,
        scaleY = renderedSize.height.toFloat() / displayedSize.height,
        filters = filters,
        input = { region -> decodedTile(region, imageSize) },
    )
    val size = renderer.size
    val bandRows = (BAND_BYTES / (size.width.toLong() * BYTES_PER_PIXEL)).toInt().coerceIn(1, size.height)
    return renderer.renderAll(
        (0..<size.height step bandRows).map { top -> IntRect(0, top, size.width, minOf(top + bandRows, size.height)) },
    )
}

// The decoded pixels of the image's [region] and the APRON_TEXELS around it a scaling filter reads, copied out so
// that what goes to the GPU stays within the size of a texture
private fun PlatformBitmap.decodedTile(region: IntRect, imageSize: IntSize): DecodedTile {
    val pixelsPerUnitX = pixelWidth.toFloat() / imageSize.width
    val pixelsPerUnitY = pixelHeight.toFloat() / imageSize.height
    val copied = IntRect(
        left = maxOf(0, floor(region.left * pixelsPerUnitX).toInt() - APRON_TEXELS),
        top = maxOf(0, floor(region.top * pixelsPerUnitY).toInt() - APRON_TEXELS),
        right = minOf(pixelWidth, ceil(region.right * pixelsPerUnitX).toInt() + APRON_TEXELS),
        bottom = minOf(pixelHeight, ceil(region.bottom * pixelsPerUnitY).toInt() + APRON_TEXELS),
    )
    val covered = Rect(
        left = copied.left / pixelsPerUnitX,
        top = copied.top / pixelsPerUnitY,
        right = copied.right / pixelsPerUnitX,
        bottom = copied.bottom / pixelsPerUnitY,
    )
    return DecodedTile(copyRegion(copied), covered)
}

private const val BAND_BYTES = 4L * 1024 * 1024
