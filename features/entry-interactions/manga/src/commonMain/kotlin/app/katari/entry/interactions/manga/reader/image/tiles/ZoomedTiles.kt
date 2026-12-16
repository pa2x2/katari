package app.katari.entry.interactions.manga.reader.image.tiles

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toRect
import app.katari.core.image.release
import app.katari.entry.interactions.manga.reader.image.filter.PageFilters
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.layout.displayedSize
import app.katari.entry.interactions.manga.reader.image.render.FRAMES_BEFORE_RELEASE
import app.katari.entry.interactions.manga.reader.image.render.PageRenderer
import app.katari.entry.interactions.manga.reader.image.render.RenderedRegion
import app.katari.entry.interactions.manga.reader.image.render.drawRendered
import app.katari.entry.interactions.manga.reader.image.source.PageImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor

/**
 * The visible part of a zoomed-in page rendered through its filters at the magnification it is zoomed to, in tiles on a
 * grid fixed to the magnified page, so the page shows one rendered pixel per screen pixel rather than its fitted
 * rendering magnified. Tiles of the last magnification stay drawn, magnified, until the new one's are rendered.
 */
internal class ZoomedTiles(private val image: PageImage.Still, private val layout: PageImageLayout) {
    private val displayedSize = layout.displayedSize(image.size)
    private var shown by mutableStateOf(Rendering.None)

    /**
     * Renders the tiles [view] shows of the page laid out at [boxSize] through [filters] while it is magnified, from the
     * image's enhanced version when one is shown, and drops them once it is not. Runs until cancelled, and is started
     * again when the image's version changes.
     */
    suspend fun follow(view: () -> PageImageView, boxSize: IntSize, filters: PageFilters) = coroutineScope {
        if (boxSize.width <= 0 || boxSize.height <= 0 || displayedSize.width <= 0) return@coroutineScope
        snapshotFlow { view().zoom }.distinctUntilChanged().collectLatest { magnification ->
            if (magnification < 1f + MAGNIFIED_TOLERANCE) {
                replace(Rendering.None)
                return@collectLatest
            }
            // A magnification still changing, as under a pinch, is shown from the last one's tiles: rendering a new set
            // every frame would take longer than the frame
            repeat(SETTLING_FRAMES) { withFrameNanos { } }
            val scaleX = boxSize.width.toFloat() / displayedSize.width * magnification
            val scaleY = boxSize.height.toFloat() / displayedSize.height * magnification
            val version = decodedVersion(image.version.value, scaleX)
            val sampleSize = sampleSizeFor(scaleX / version.density)
            val renderer = PageRenderer(image.size, layout, scaleX, scaleY, filters) { source ->
                val covered = PageTile(source, sampleSize).withApron(image.size)
                image.decode(covered, sampleSize, version)?.let { DecodedTile(it, covered.toRect()) }
            }
            // Each pass finishes before taking the latest view, so a page panned without pause still gets its tiles
            snapshotFlow { view().visible }.conflate().collect { visible ->
                val current = shown.takeIf {
                    it.magnification == magnification && it.filters == filters && it.version == version
                }
                val kept = current?.tiles.orEmpty()
                val wanted = tilesShowing(visible, magnification, renderer.size)
                val rendered = renderer.renderAll(wanted.filter { it !in kept }).associateBy { it.shown }
                replace(Rendering(magnification, filters, version, kept.filterKeys { it in wanted } + rendered))
            }
        }
    }

    /** Draws the tiles rendered so far over the page's layout box, in the box's pixels. */
    fun DrawScope.draw(paint: Paint) {
        val rendering = shown
        if (rendering.tiles.isEmpty()) return
        scale(1f / rendering.magnification, Offset.Zero) { drawRendered(rendering.tiles.values, paint) }
    }

    /** Frees every tile; nothing is drawn afterwards. */
    fun clear() {
        shown.tiles.values.forEach { it.pixels.release() }
        shown = Rendering.None
    }

    private fun CoroutineScope.replace(next: Rendering) {
        val dropped = shown.tiles.values.filter { tile -> next.tiles.values.none { it === tile } }
        shown = next
        if (dropped.isEmpty()) return
        // A frame being drawn, or one the platform renders behind the main thread, may still use the dropped tiles
        launch {
            try {
                repeat(FRAMES_BEFORE_RELEASE) { withFrameNanos { } }
            } finally {
                dropped.forEach { it.pixels.release() }
            }
        }
    }

    private class Rendering(
        val magnification: Float,
        val filters: PageFilters?,
        val version: PageImage.Still.Version,
        val tiles: Map<IntRect, RenderedRegion>,
    ) {
        companion object {
            val None =
                Rendering(
                    magnification = 1f,
                    filters = null,
                    version = PageImage.Still.Version.File,
                    tiles = emptyMap(),
                )
        }
    }
}

// The grid cells, in the magnified page's pixels, that cover [visible], a part of the page's box in its pixels
private fun tilesShowing(visible: IntRect, magnification: Float, pageSize: IntSize): List<IntRect> {
    if (visible.isEmpty) return emptyList()
    val firstColumn = floor(visible.left * magnification).toInt() / TILE_PIXELS
    val firstRow = floor(visible.top * magnification).toInt() / TILE_PIXELS
    val lastColumn = (ceil(visible.right * magnification).toInt().coerceAtMost(pageSize.width) - 1) / TILE_PIXELS
    val lastRow = (ceil(visible.bottom * magnification).toInt().coerceAtMost(pageSize.height) - 1) / TILE_PIXELS
    return buildList {
        for (row in firstRow..lastRow) {
            for (column in firstColumn..lastColumn) {
                val left = column * TILE_PIXELS
                val top = row * TILE_PIXELS
                add(
                    IntRect(
                        left,
                        top,
                        minOf(left + TILE_PIXELS, pageSize.width),
                        minOf(top + TILE_PIXELS, pageSize.height),
                    ),
                )
            }
        }
    }
}

// Above this, the fitted rendering magnified shows its pixels
private const val MAGNIFIED_TOLERANCE = 0.01f

private const val SETTLING_FRAMES = 2

// A tile's side on screen; small enough to render quickly, large enough to keep the number of draws low
private const val TILE_PIXELS = 1024
