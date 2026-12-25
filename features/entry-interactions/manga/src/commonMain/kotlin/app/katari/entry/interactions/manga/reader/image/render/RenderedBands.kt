package app.katari.entry.interactions.manga.reader.image.render

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import app.katari.core.image.PlatformBitmap
import app.katari.entry.interactions.manga.reader.image.filter.PageFilters
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout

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
    )
    val size = renderer.size
    val bandRows = (BAND_BYTES / (size.width.toLong() * BYTES_PER_PIXEL)).toInt().coerceIn(1, size.height)
    val bands = (0..<size.height step bandRows).map { top ->
        IntRect(0, top, size.width, minOf(top + bandRows, size.height))
    }
    return RenderedPage(size, renderer.renderAll(bands, decoded = this, covered))
}

private const val BAND_BYTES = 4L * 1024 * 1024
