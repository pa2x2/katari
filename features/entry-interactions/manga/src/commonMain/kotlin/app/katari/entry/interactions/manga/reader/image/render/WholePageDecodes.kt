package app.katari.entry.interactions.manga.reader.image.render

import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.decode.ImageRegionDecoder
import app.katari.core.image.release
import app.katari.entry.interactions.manga.reader.image.source.OpeningDecode
import app.katari.entry.interactions.manga.reader.image.tiles.sampleSizeFor
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/**
 * Decodes the whole page file [decoder] reads for the page's first render, at the resolution a page shown at
 * [screenPixelsPerFilePixel] renders from, or full while that isn't known yet. It waits for its turn among the other
 * pages' whole decodes by [decodeUrgency] as a render's decode does. Returns null when the file can't be decoded.
 */
internal suspend fun decodeForFirstRender(
    decoder: ImageRegionDecoder,
    screenPixelsPerFilePixel: Float?,
    decodeUrgency: () -> Int,
): OpeningDecode? {
    val fileSize = IntSize(decoder.width, decoder.height)
    val sampleSize = screenPixelsPerFilePixel?.let { wholeSampleSize(fileSize, density = 1, it) } ?: 1
    val bytes = decodedBytes(fileSize, density = 1, sampleSize)
    val decoded = inWholeDecodeTurn(bytes, decodeUrgency, PlatformBitmap::release) {
        decoder.decode(IntRect(0, 0, fileSize.width, fileSize.height), sampleSize)
    }
    return decoded?.let { OpeningDecode(it, sampleSize, fileSize) }
}

/**
 * The sample size a page of [size] in a version of [density] decodes whole at to show at [screenPixelsPerImagePixel]:
 * the coarsest that keeps a decoded pixel per screen pixel, coarser still when the page would otherwise take more than
 * [MAX_PAGE_BYTES].
 */
internal fun wholeSampleSize(size: IntSize, density: Int, screenPixelsPerImagePixel: Float): Int {
    var sampleSize = sampleSizeFor(screenPixelsPerImagePixel / density)
    while (decodedBytes(size, density, sampleSize) > MAX_PAGE_BYTES) sampleSize *= 2
    return sampleSize
}

/**
 * Runs [decode], which decodes [bytes] of pixels, once its turn comes among the other whole decodes by [decodeUrgency],
 * lowest first, read again each time a turn is given. A native decode runs to its end whether its caller still waits or
 * not, so what it made for a caller that has left is freed by [release] rather than dropped.
 */
internal suspend fun <T : Any> inWholeDecodeTurn(
    bytes: Long,
    decodeUrgency: () -> Int,
    release: (T) -> Unit,
    decode: suspend () -> T?,
): T? = wholeDecodes.run(bytes, decodeUrgency) { keptWhileWaited(release, decode) }

/** What [make] returns, which can't be stopped, or [release]d once made when its caller has left meanwhile. */
internal suspend fun <T : Any> keptWhileWaited(release: (T) -> Unit, make: suspend () -> T?): T? {
    val made = withContext(NonCancellable) { make() }
    if (!currentCoroutineContext().isActive) made?.let(release)
    currentCoroutineContext().ensureActive()
    return made
}

internal fun decodedBytes(size: IntSize, density: Int, sampleSize: Int): Long =
    (size.width * density / sampleSize).toLong() * (size.height * density / sampleSize) * BYTES_PER_PIXEL

internal const val BYTES_PER_PIXEL = 4

internal const val MAX_PAGE_BYTES = 128L * 1024 * 1024

// Each decode holds the whole page until its bands are rendered, and a reader shows several pages at once. Two run
// together, one on each of a phone's fast cores, while they hold no more than the largest page alone.
private val wholeDecodes = WholeDecodeQueue(slots = 2, bytes = MAX_PAGE_BYTES)
