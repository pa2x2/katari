package app.katari.entry.interactions.manga.reader.image.tiles

import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.toRect
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.release
import app.katari.entry.interactions.manga.reader.image.render.PageRenderer
import app.katari.entry.interactions.manga.reader.image.render.RenderedRegion
import app.katari.entry.interactions.manga.reader.image.render.decodedBytes
import app.katari.entry.interactions.manga.reader.image.render.keptWhileWaited
import app.katari.entry.interactions.manga.reader.image.render.renderEach
import app.katari.entry.interactions.manga.reader.image.render.union
import app.katari.entry.interactions.manga.reader.image.source.PageImage

/**
 * Renders [tiles], rectangles of the page [renderer] renders from this image, from its [version] decoded at
 * 1/[sampleSize] of its resolution, and returns those that could be decoded. Tiles are cut out of decodes they share:
 * the decoder reads every row above a region again for most formats, and the whole image for some, so a decode of
 * each tile would cost nearly as much as one of them all. Frees what it rendered if it fails or is cancelled.
 */
internal suspend fun PageImage.Still.renderTiles(
    tiles: List<IntRect>,
    renderer: PageRenderer,
    version: PageImage.Still.Version,
    sampleSize: Int,
): List<RenderedRegion> {
    val shared = sharedDecodes(tiles, renderer::sourceOf) { region ->
        decodedBytes(region.size, version.density, sampleSize) <= MAX_SHARED_BYTES
    }
    return renderEach(shared) { decode ->
        val covered = decode.source.withApron(sampleSize, size)
        val pixels = keptWhileWaited(PlatformBitmap::release) { decode(covered, sampleSize, version) }
            ?: return@renderEach emptyList()
        try {
            renderer.renderAll(decode.tiles, pixels, covered.toRect())
        } finally {
            pixels.release()
        }
    }
}

/** [tiles] rendered from one decode of [source], the part of the image that holds what all of them show. */
private class SharedDecode(val source: IntRect, val tiles: List<IntRect>)

/**
 * Groups [tiles], each showing its [sourceOf] the image, into decodes that [fits] accepts. Tiles are joined only where
 * together they cover nothing between them, so a row, a column or a screen of tiles is one decode, while the L a
 * diagonal pan uncovers is two: for a format that skips rows cheaply, as JPEG does, decoding the tiles rendered already
 * would cost more than it saves. The tiles are taken in the order of the image's rows, not the page's, which a split or
 * turned page shows in another order.
 */
private fun sharedDecodes(
    tiles: List<IntRect>,
    sourceOf: (IntRect) -> IntRect?,
    fits: (IntRect) -> Boolean,
): List<SharedDecode> {
    val single = tiles.mapNotNull { tile -> sourceOf(tile)?.let { SharedDecode(it, listOf(tile)) } }
    val shared = mutableListOf<SharedDecode>()
    single.sortedWith(compareBy({ it.source.top }, { it.source.left })).forEach { next ->
        var decode = next
        // A tile that completes a row lets the row join the ones above it
        while (true) {
            val joined = shared.lastOrNull()?.joinedWith(decode)?.takeIf { fits(it.source) } ?: break
            shared.removeAt(shared.lastIndex)
            decode = joined
        }
        shared += decode
    }
    return shared
}

// Null when the decode for both would cover more than theirs do
private fun SharedDecode.joinedWith(other: SharedDecode): SharedDecode? {
    val both = source.union(other.source)
    return SharedDecode(both, tiles + other.tiles).takeIf { both.area <= source.area + other.source.area }
}

private val IntRect.area: Long get() = width.toLong() * height

// Holds a phone's screen of tiles in one decode whenever they enlarge the decoded pixels. Only a page far larger than
// the screen, zoomed in a little, needs more than one.
private const val MAX_SHARED_BYTES = 64L * 1024 * 1024
