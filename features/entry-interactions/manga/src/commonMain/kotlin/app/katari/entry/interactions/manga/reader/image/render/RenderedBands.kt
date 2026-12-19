package app.katari.entry.interactions.manga.reader.image.render

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.copyRegion
import app.katari.core.image.pixelHeight
import app.katari.core.image.pixelWidth
import app.katari.entry.interactions.manga.reader.image.filter.PageFilters
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.tiles.APRON_TEXELS
import app.katari.entry.interactions.manga.reader.image.tiles.DecodedTile
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Renders an image of [imageSize] shown in [layout] from these decoded pixels, which cover [covered] in the image's own
 * pixels, all of it and maybe more, at [scale] pixels per displayed pixel through [filters], in bands of about
 * [BAND_BYTES] each so each takes about as long to upload.
 */
internal suspend fun PlatformBitmap.renderBands(
    covered: Rect,
    imageSize: IntSize,
    layout: PageImageLayout,
    scale: Size,
    filters: PageFilters,
): RenderedPage {
    val renderer = PageRenderer(
        imageSize = imageSize,
        layout = layout,
        scaleX = scale.width,
        scaleY = scale.height,
        filters = filters,
        input = { region -> decodedTile(region, covered) },
    )
    val size = renderer.size
    val bandRows = (BAND_BYTES / (size.width.toLong() * BYTES_PER_PIXEL)).toInt().coerceIn(1, size.height)
    val bands = renderer.renderAll(
        (0..<size.height step bandRows).map { top -> IntRect(0, top, size.width, minOf(top + bandRows, size.height)) },
    )
    return RenderedPage(size, bands)
}

// The decoded pixels of the image's [region] and the APRON_TEXELS around it a scaling filter reads, copied out so
// that what goes to the GPU stays within the size of a texture
private fun PlatformBitmap.decodedTile(region: IntRect, covered: Rect): DecodedTile {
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

private const val BAND_BYTES = 4L * 1024 * 1024
