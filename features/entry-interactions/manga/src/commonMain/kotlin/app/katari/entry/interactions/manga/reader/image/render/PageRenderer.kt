package app.katari.entry.interactions.manga.reader.image.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import app.katari.core.image.draw.concurrentBitmapRenders
import app.katari.core.image.draw.drawBitmap
import app.katari.core.image.draw.renderBitmap
import app.katari.core.image.draw.sharpeningEffect
import app.katari.core.image.release
import app.katari.entry.interactions.manga.reader.image.filter.PageFilters
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.layout.displayedSize
import app.katari.entry.interactions.manga.reader.image.layout.pageImagePaint
import app.katari.entry.interactions.manga.reader.image.layout.pieces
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
 * Renders a page, an image of [imageSize] shown in [layout], through [filters] at [scaleX] by [scaleY] pixels per
 * displayed pixel, a rectangle at a time. [input] decodes the pixels of a region of the image, in its own pixels, or
 * null when it can't.
 */
internal class PageRenderer(
    imageSize: IntSize,
    layout: PageImageLayout,
    private val scaleX: Float,
    private val scaleY: Float,
    private val filters: PageFilters,
    private val input: suspend (IntRect) -> DecodedTile?,
) {
    private val pieces = layout.pieces(imageSize)
    private val displayedSize = layout.displayedSize(imageSize)
    private val sharpening = sharpeningEffect(filters.sharpening)

    /** The rendered page's pixels, the last row and column only partly covered when the scale doesn't end on one. */
    val size = IntSize(wholePixels(displayedSize.width * scaleX), wholePixels(displayedSize.height * scaleY))

    /**
     * Renders every rectangle of [regions], as many at once as the platform renders, and returns those of the page.
     * Frees what it rendered if it fails or is cancelled.
     */
    suspend fun renderAll(regions: List<IntRect>): List<RenderedRegion> {
        val renders = Semaphore(concurrentBitmapRenders)
        return coroutineScope {
            val rendered = regions.map { async(Dispatchers.Default) { renders.withPermit { render(it) } } }
            try {
                rendered.awaitAll().filterNotNull()
            } catch (e: Throwable) {
                withContext(NonCancellable) {
                    rendered.forEach { region ->
                        if (region.isCompleted && !region.isCancelled) {
                            region.getCompleted()?.pixels?.release()
                        } else {
                            region.cancel()
                        }
                    }
                }
                throw e
            }
        }
    }

    private suspend fun render(shown: IntRect): RenderedRegion? {
        val pixels = IntRect(
            left = maxOf(0, shown.left - SHARPENED_EDGE_PIXELS),
            top = maxOf(0, shown.top - SHARPENED_EDGE_PIXELS),
            right = minOf(size.width, shown.right + SHARPENED_EDGE_PIXELS),
            bottom = minOf(size.height, shown.bottom + SHARPENED_EDGE_PIXELS),
        )
        val displayed = IntRect(
            left = floor(pixels.left / scaleX).toInt(),
            top = floor(pixels.top / scaleY).toInt(),
            right = ceil(pixels.right / scaleX).toInt().coerceAtMost(displayedSize.width),
            bottom = ceil(pixels.bottom / scaleY).toInt().coerceAtMost(displayedSize.height),
        )
        val source = pieces.mapNotNull { it.sourceShowing(displayed) }.reduceOrNull(IntRect::union) ?: return null
        val decoded = input(source) ?: return null
        // A scaling filter's uniforms are set per draw, so each rectangle, rendered on its own thread, takes its own.
        // Only pixels enlarged on screen are scaled by it.
        val scaling = filters.scaling.takeIf { scaleX > decoded.image.width / decoded.covered.width }?.filter()
        val paint = pageImagePaint()
        try {
            val draw: DrawScope.() -> Unit = {
                translate(-pixels.left.toFloat(), -pixels.top.toFloat()) {
                    scale(scaleX, scaleY, Offset.Zero) {
                        drawTiles(pieces, mapOf(PageTile(source, sampleSize = 1) to decoded), paint, scaling)
                    }
                }
            }
            val rendered = if (scaling == null && sharpening == null) {
                drawBitmap(pixels.width, pixels.height, draw)
            } else {
                renderBitmap(pixels.width, pixels.height, sharpening, draw)
            }
            return RenderedRegion(rendered, shown, pixels.topLeft)
        } finally {
            decoded.pixels.release()
        }
    }
}

// A size computed as a whole number of pixels comes back from floats a hair above it, which must not add a pixel
private fun wholePixels(extent: Float): Int = ceil(extent - SIZE_TOLERANCE).toInt()

private fun IntRect.union(other: IntRect) = IntRect(
    minOf(left, other.left),
    minOf(top, other.top),
    maxOf(right, other.right),
    maxOf(bottom, other.bottom),
)

// Sharpening reads one pixel past each side
private const val SHARPENED_EDGE_PIXELS = 1

private const val SIZE_TOLERANCE = 0.01f
