package app.katari.entry.interactions.manga.reader.image.strips

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import app.katari.entry.interactions.manga.reader.image.filter.LocalPageFilters
import app.katari.entry.interactions.manga.reader.image.filter.PageFilters
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.layout.rememberPageImagePaint
import app.katari.entry.interactions.manga.reader.image.source.PageImage
import app.katari.entry.interactions.manga.reader.image.tiles.clipToWholePixels

/**
 * Draws a still page [image] in [layout], stretched over the composable's size, from strips decoded once for [width],
 * the page's width on screen in pixels, through the [LocalPageFilters], or taken from [prepared] when it has them
 * decoded for those already. [onFailed] is told when the image can't be decoded. The caller sizes the composable to the
 * displayed page's aspect ratio.
 *
 * The width comes from the caller rather than from measuring: a page composed ahead of the screen is not measured
 * again until it scrolls in, so a decode waiting for its size would start only once the page is already in view.
 */
@Composable
internal fun StripPageImage(
    image: PageImage.Still,
    layout: PageImageLayout,
    width: Int,
    onFailed: () -> Unit,
    modifier: Modifier = Modifier,
    prepared: suspend (PageFilters) -> PageStrips? = { null },
) {
    val filters = LocalPageFilters.current
    var strips by remember(image, layout) { mutableStateOf<PageStrips?>(null) }
    LaunchedEffect(image, layout, width, filters) {
        if (width <= 0) return@LaunchedEffect
        val decoded = prepared(filters) ?: image.decodeStrips(layout, width, filters)
        if (decoded == null) {
            // A closed image is being replaced by the page loading again, not unreadable
            if (!image.isClosed) onFailed()
            return@LaunchedEffect
        }
        val previous = strips
        strips = decoded
        // A frame being drawn, or one the platform renders behind the main thread, may still use the old bands
        if (previous != null) {
            try {
                repeat(FRAMES_BEFORE_RELEASE) { withFrameNanos { } }
            } finally {
                previous.release()
            }
        }
    }
    DisposableEffect(image, layout) { onDispose { strips?.release() } }
    val paint = rememberPageImagePaint()
    Canvas(modifier) {
        val shown = strips ?: return@Canvas
        // One to one but for a page too large to render at its size on screen, or one whose new size is still decoding
        scale(size.width / shown.size.width, size.height / shown.size.height, Offset.Zero) {
            shown.bands.forEach { band ->
                translate(top = band.top.toFloat()) {
                    clipToWholePixels(shown.size.width.toFloat(), (band.bottom - band.top).toFloat()) {
                        val offset = Offset(0f, (band.pixelsTop - band.top).toFloat())
                        drawIntoCanvas { it.drawImage(band.image, offset, paint) }
                    }
                }
            }
        }
    }
}

private const val FRAMES_BEFORE_RELEASE = 2
