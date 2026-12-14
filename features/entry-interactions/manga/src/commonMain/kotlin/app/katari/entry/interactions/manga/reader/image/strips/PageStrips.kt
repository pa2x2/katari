package app.katari.entry.interactions.manga.reader.image.strips

import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import app.katari.core.image.release
import app.katari.entry.interactions.manga.reader.image.filter.PageFilters
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.layout.displayedSize
import app.katari.entry.interactions.manga.reader.image.source.PageImage
import app.katari.entry.interactions.manga.reader.image.tiles.sampleSizeFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * A still page decoded whole and rendered at its size on screen, [size], as bands of rows each a bitmap of its own. The
 * long strip shows pages whole and scrolls through them fast, so it decodes each page once rather than in tiles: a
 * region decoder reads every row above a region again for most formats, which makes tiles of a tall page cost many
 * times the page. Bands keep each upload to the GPU small, so scrolling into a page does not stall on one huge texture.
 */
internal class PageStrips(val size: IntSize, val bands: List<StripBand>) {
    /**
     * Frees every band, away from the calling thread: unmapping a tall page's bands takes tens of milliseconds, which
     * on the main thread drops frames as the page leaves the strip. The strips are not drawn afterwards.
     */
    fun release() {
        releases.launch { bands.forEach { it.pixels.release() } }
    }
}

/**
 * Decodes this page shown in [layout], [displayedWidth] screen pixels wide, at the coarsest resolution that keeps a
 * decoded pixel per screen pixel, coarser still when the page would otherwise take more than [MAX_PAGE_BYTES], and
 * renders it through [filters] at its size on screen. Returns null when the image can't be decoded or was closed.
 */
internal suspend fun PageImage.Still.decodeStrips(
    layout: PageImageLayout,
    displayedWidth: Int,
    filters: PageFilters,
): PageStrips? {
    val displayedSize = layout.displayedSize(size)
    if (displayedWidth <= 0 || displayedSize.width <= 0) return null
    var sampleSize = sampleSizeFor(displayedWidth.toFloat() / displayedSize.width)
    while (decodedBytes(size, sampleSize) > MAX_PAGE_BYTES) sampleSize *= 2

    return stripDecodes.withPermit {
        // A native decode runs to its end whether its caller still waits or not, so the strips cut for a caller that
        // has left are freed here rather than dropped
        val strips = withContext(NonCancellable) {
            decodeWhole(layout, renderedSize(displayedSize, displayedWidth), sampleSize, filters)
        }
        if (!currentCoroutineContext().isActive) strips?.release()
        currentCoroutineContext().ensureActive()
        strips
    }
}

private suspend fun PageImage.Still.decodeWhole(
    layout: PageImageLayout,
    renderedSize: IntSize,
    sampleSize: Int,
    filters: PageFilters,
): PageStrips? {
    val page = decode(IntRect(0, 0, size.width, size.height), sampleSize) ?: return null
    // The whole page is freed here too rather than on the caller's thread, the main one for a page being composed
    return withContext(Dispatchers.Default) {
        try {
            PageStrips(renderedSize, page.renderBands(size, layout, renderedSize, filters))
        } finally {
            page.release()
        }
    }
}

// The page's size on screen, as the strip sizes it, unless that takes more than MAX_PAGE_BYTES: an image far narrower
// than the screen is then rendered only as large as fits and stretched the rest of the way when drawn
private fun renderedSize(displayedSize: IntSize, displayedWidth: Int): IntSize {
    val height = (displayedWidth.toDouble() * displayedSize.height / displayedSize.width).roundToInt()
    val bytes = displayedWidth.toDouble() * height * BYTES_PER_PIXEL
    if (bytes <= MAX_PAGE_BYTES) return IntSize(displayedWidth, height)
    val shrink = sqrt(MAX_PAGE_BYTES / bytes)
    return IntSize((displayedWidth * shrink).toInt().coerceAtLeast(1), (height * shrink).toInt().coerceAtLeast(1))
}

private fun decodedBytes(size: IntSize, sampleSize: Int): Long =
    (size.width / sampleSize).toLong() * (size.height / sampleSize) * BYTES_PER_PIXEL

internal const val BYTES_PER_PIXEL = 4

private const val MAX_PAGE_BYTES = 128L * 1024 * 1024

// Each decode holds the whole page until its bands are rendered, and the long strip shows several pages at once
private val stripDecodes = Semaphore(1)

private val releases = CoroutineScope(SupervisorJob() + Dispatchers.Default)
