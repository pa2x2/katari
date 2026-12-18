package app.katari.entry.interactions.manga.reader.image.render

import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.pixelWidth
import app.katari.core.image.release
import app.katari.core.image.startUpload
import app.katari.entry.interactions.manga.reader.image.filter.PageFilters
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.layout.displayedSize
import app.katari.entry.interactions.manga.reader.image.memory.releaseInBackground
import app.katari.entry.interactions.manga.reader.image.source.PageImage
import app.katari.entry.interactions.manga.reader.image.tiles.decodedVersion
import app.katari.entry.interactions.manga.reader.image.tiles.sampleSizeFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * A still page decoded whole and rendered, [size] pixels large, as bands of rows each a bitmap of its own. A
 * page shown whole is decoded once rather than in tiles: a region decoder reads every row above a region again for
 * most formats, which makes tiles of a tall page cost many times the page. Bands keep each upload to the GPU small, so
 * scrolling into a page does not stall on one huge texture.
 */
internal class RenderedPage(val size: IntSize, val bands: List<RenderedRegion>) {
    /**
     * Uploads the bands to the GPU ahead of the frame that first draws the page, one a frame, as each takes the render
     * thread a few milliseconds that the frames drawn meanwhile can't wait for all at once.
     */
    suspend fun uploadAhead() {
        bands.forEach {
            it.pixels.startUpload()
            withFrameNanos { }
        }
    }

    /** Frees every band, away from the calling thread. The page is not drawn afterwards. */
    fun release() {
        releaseInBackground { bands.forEach { it.pixels.release() } }
    }
}

/**
 * Decodes this page shown in [layout] [displayedWidth] screen pixels wide, as tall as its shape makes it, and renders
 * it through [filters] as [decodeRendered] does, in its turn by [decodeUrgency].
 */
internal suspend fun PageImage.Still.decodeAtWidth(
    layout: PageImageLayout,
    displayedWidth: Int,
    filters: PageFilters,
    decodeUrgency: () -> Int,
): RenderedPage? {
    val displayedSize = layout.displayedSize(size)
    if (displayedWidth <= 0 || displayedSize.width <= 0) return null
    val height = (displayedWidth.toDouble() * displayedSize.height / displayedSize.width).roundToInt()
    return decodeRendered(layout, IntSize(displayedWidth, height), filters, decodeUrgency)
}

/**
 * Decodes this page shown in [layout] at [shownSize] screen pixels, from its enhanced version when one is shown and the
 * page shows larger than its own pixels or the version has the page's own density, at the coarsest resolution that keeps a decoded pixel per screen pixel, coarser
 * still when the page would otherwise take more than [MAX_PAGE_BYTES], and renders it through [filters] at that size.
 * It waits for its turn among the other pages' decodes by [decodeUrgency], lowest first, read again each time a turn is
 * given. Returns null when the image can't be decoded or was closed.
 */
internal suspend fun PageImage.Still.decodeRendered(
    layout: PageImageLayout,
    shownSize: IntSize,
    filters: PageFilters,
    decodeUrgency: () -> Int,
): RenderedPage? {
    val displayedSize = layout.displayedSize(size)
    if (shownSize.width <= 0 || shownSize.height <= 0 || displayedSize.width <= 0) return null
    val screenPixelsPerImagePixel = shownSize.width.toFloat() / displayedSize.width
    val version = decodedVersion(version.value, screenPixelsPerImagePixel)
    var sampleSize = sampleSizeFor(screenPixelsPerImagePixel / version.density)
    while (decodedBytes(size, version.density, sampleSize) > MAX_PAGE_BYTES) sampleSize *= 2

    return wholeDecodes.run(decodedBytes(size, version.density, sampleSize), decodeUrgency) {
        // A native decode runs to its end whether its caller still waits or not, so the page rendered for a caller that
        // has left is freed here rather than dropped
        val page = withContext(NonCancellable) {
            decodeWhole(layout, shownSize, version, sampleSize, filters)
        }
        if (!currentCoroutineContext().isActive) page?.release()
        currentCoroutineContext().ensureActive()
        page
    }
}

private suspend fun PageImage.Still.decodeWhole(
    layout: PageImageLayout,
    shownSize: IntSize,
    version: PageImage.Still.Version,
    sampleSize: Int,
    filters: PageFilters,
): RenderedPage? {
    val page = decode(IntRect(0, 0, size.width, size.height), sampleSize, version) ?: return null
    // The whole page is freed here too rather than on the caller's thread, the main one for a page being composed
    return withContext(Dispatchers.Default) {
        try {
            page.renderBands(size, layout, renderScale(page, layout, shownSize, filters), filters)
        } finally {
            page.release()
        }
    }
}

// Pixels per displayed pixel of [page], the decoded image, rendered through [filters] to be shown at [shownSize].
// Filters that leave it as it looks drawn scaled render it at its decoded size, which drawing stretches: a copy on the
// CPU costs far less than a render on the GPU, which waits its turn on the app's render thread.
private fun PageImage.Still.renderScale(
    page: PlatformBitmap,
    layout: PageImageLayout,
    shownSize: IntSize,
    filters: PageFilters,
): Size {
    val displayedSize = layout.displayedSize(size)
    val decodedPerUnit = page.pixelWidth.toFloat() / size.width
    if (!filters.change(enlarged = shownSize.width > displayedSize.width * decodedPerUnit)) {
        return Size(decodedPerUnit, decodedPerUnit)
    }
    val rendered = renderedSize(shownSize)
    return Size(rendered.width.toFloat() / displayedSize.width, rendered.height.toFloat() / displayedSize.height)
}

// The page's size on screen unless that takes more than MAX_PAGE_BYTES: an image far smaller than the screen is then
// rendered only as large as fits and stretched the rest of the way when drawn
private fun renderedSize(shownSize: IntSize): IntSize {
    val bytes = shownSize.width.toDouble() * shownSize.height * BYTES_PER_PIXEL
    if (bytes <= MAX_PAGE_BYTES) return shownSize
    val shrink = sqrt(MAX_PAGE_BYTES / bytes)
    return IntSize(
        (shownSize.width * shrink).toInt().coerceAtLeast(1),
        (shownSize.height * shrink).toInt().coerceAtLeast(1),
    )
}

private fun decodedBytes(size: IntSize, density: Int, sampleSize: Int): Long =
    (size.width * density / sampleSize).toLong() * (size.height * density / sampleSize) * BYTES_PER_PIXEL

internal const val BYTES_PER_PIXEL = 4

private const val MAX_PAGE_BYTES = 128L * 1024 * 1024

// Each decode holds the whole page until its bands are rendered, and a reader shows several pages at once. Two run
// together, one on each of a phone's fast cores, while they hold no more than the largest page alone.
private val wholeDecodes = WholeDecodeQueue(slots = 2, bytes = MAX_PAGE_BYTES)
