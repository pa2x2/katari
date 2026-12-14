package app.katari.entry.interactions.manga.reader.image.strips

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.asImageBitmap
import app.katari.core.image.copyRegion
import app.katari.core.image.draw.concurrentBitmapRenders
import app.katari.core.image.draw.renderBitmap
import app.katari.core.image.draw.sharpeningEffect
import app.katari.core.image.pixelHeight
import app.katari.core.image.pixelWidth
import app.katari.core.image.release
import app.katari.entry.interactions.manga.reader.image.filter.PageFilters
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.layout.displayedSize
import app.katari.entry.interactions.manga.reader.image.layout.pageImagePaint
import app.katari.entry.interactions.manga.reader.image.layout.pieces
import app.katari.entry.interactions.manga.reader.image.tiles.APRON_TEXELS
import app.katari.entry.interactions.manga.reader.image.tiles.DecodedTile
import app.katari.entry.interactions.manga.reader.image.tiles.PageTile
import app.katari.entry.interactions.manga.reader.image.tiles.drawTiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Rows [top] until [bottom] of a page rendered at its size on screen. [pixels] start at row [pixelsTop] and hold a row
 * more on each side where the page goes on, which sharpening read as the rows' neighbours and drawing leaves out.
 */
internal class StripBand(val pixels: PlatformBitmap, val top: Int, val bottom: Int, val pixelsTop: Int) {
    val image: ImageBitmap = pixels.asImageBitmap()
}

/**
 * Renders this decoded page, all of an image of [imageSize] shown in [layout], at [renderedSize] through [filters], in
 * bands of about [BAND_BYTES] each so each takes about as long to upload, as many at once as the platform renders.
 */
internal suspend fun PlatformBitmap.renderBands(
    imageSize: IntSize,
    layout: PageImageLayout,
    renderedSize: IntSize,
    filters: PageFilters,
): List<StripBand> {
    val page = RenderedPage(this, imageSize, layout, renderedSize, filters)
    val bandRows = (BAND_BYTES / (renderedSize.width.toLong() * BYTES_PER_PIXEL)).toInt().coerceIn(
        1,
        renderedSize.height,
    )
    val renders = Semaphore(concurrentBitmapRenders)
    return coroutineScope {
        val bands = (0..<renderedSize.height step bandRows).map { top ->
            async(Dispatchers.Default) {
                renders.withPermit { page.band(top, minOf(top + bandRows, renderedSize.height)) }
            }
        }
        try {
            bands.awaitAll()
        } catch (e: Throwable) {
            withContext(NonCancellable) {
                bands.forEach { band ->
                    if (band.isCompleted && !band.isCancelled) band.getCompleted().pixels.release() else band.cancel()
                }
            }
            throw e
        }
    }
}

private class RenderedPage(
    private val decoded: PlatformBitmap,
    private val imageSize: IntSize,
    layout: PageImageLayout,
    private val renderedSize: IntSize,
    private val filters: PageFilters,
) {
    private val pieces = layout.pieces(imageSize)
    private val displayedSize = layout.displayedSize(imageSize)
    private val scaleX = renderedSize.width.toFloat() / displayedSize.width
    private val scaleY = renderedSize.height.toFloat() / displayedSize.height
    private val sharpening = sharpeningEffect(filters.sharpening)

    fun band(top: Int, bottom: Int): StripBand {
        val pixelsTop = maxOf(0, top - SHARPENED_EDGE_ROWS)
        val pixelsBottom = minOf(renderedSize.height, bottom + SHARPENED_EDGE_ROWS)
        val shown = IntRect(
            left = 0,
            top = floor(pixelsTop / scaleY).toInt(),
            right = displayedSize.width,
            bottom = ceil(pixelsBottom / scaleY).toInt().coerceAtMost(displayedSize.height),
        )
        val source = pieces.mapNotNull { it.sourceShowing(shown) }.reduce(IntRect::union)
        val input = decoded.decodedTile(source, imageSize)
        // A scaling filter's uniforms are set per draw, so each band, rendered on its own thread, takes its own
        val scaling = filters.scaling.filter()
        val paint = pageImagePaint()
        try {
            val pixels = renderBitmap(renderedSize.width, pixelsBottom - pixelsTop, sharpening) {
                translate(top = -pixelsTop.toFloat()) {
                    scale(scaleX, scaleY, Offset.Zero) {
                        drawTiles(pieces, mapOf(PageTile(source, sampleSize = 1) to input), paint, scaling, scaleX)
                    }
                }
            }
            return StripBand(pixels, top, bottom, pixelsTop)
        } finally {
            input.pixels.release()
        }
    }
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

private fun IntRect.union(other: IntRect) = IntRect(
    minOf(left, other.left),
    minOf(top, other.top),
    maxOf(right, other.right),
    maxOf(bottom, other.bottom),
)

// Sharpening reads one pixel past each side
private const val SHARPENED_EDGE_ROWS = 1

private const val BAND_BYTES = 4L * 1024 * 1024
