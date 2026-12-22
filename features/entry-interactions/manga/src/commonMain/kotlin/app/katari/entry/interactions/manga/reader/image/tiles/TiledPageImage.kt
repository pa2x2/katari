package app.katari.entry.interactions.manga.reader.image.tiles

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import app.katari.entry.interactions.manga.reader.image.enhancement.PageEnhancer
import app.katari.entry.interactions.manga.reader.image.filter.LocalPageFilters
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.layout.PreviewUntilDrawn
import app.katari.entry.interactions.manga.reader.image.layout.displayedSize
import app.katari.entry.interactions.manga.reader.image.layout.rememberPageImagePaint
import app.katari.entry.interactions.manga.reader.image.render.decodeRendered
import app.katari.entry.interactions.manga.reader.image.render.drawRendered
import app.katari.entry.interactions.manga.reader.image.render.rememberRenderedPage
import app.katari.entry.interactions.manga.reader.image.source.PageImage
import kotlinx.coroutines.flow.first

/**
 * Draws a still page [image] in [layout], stretched over the composable's size, rendered through the [LocalPageFilters]
 * at that size and, while [view] says it is magnified, in tiles at the magnification over the part on screen. The
 * caller sizes the composable to the displayed page's aspect ratio and places it on whole pixels, which the renderings
 * then cover one to one, and again once an enhanced version of the image is shown. [onFailed] is told when the image
 * can't be decoded. [enhancer] enhances the image once it is laid out, null while enhancement is off. [decodeUrgency]
 * ranks the page's decode against other pages', lowest first. Call it in a box: [preview], what the page showed while it
 * arrived, is drawn behind until the first rendering.
 */
@Composable
internal fun TiledPageImage(
    image: PageImage.Still,
    layout: PageImageLayout,
    preview: ImageBitmap?,
    view: () -> PageImageView,
    onFailed: () -> Unit,
    enhancer: PageEnhancer?,
    decodeUrgency: () -> Int,
    modifier: Modifier = Modifier,
) {
    val filters = LocalPageFilters.current
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val version by image.version.collectAsState()
    val request = Triple(boxSize, filters, version).takeIf { boxSize.width > 0 && boxSize.height > 0 }
    val fitted = rememberRenderedPage(image, layout, request, onFailed) { (size, requestedFilters) ->
        image.decodeRendered(layout, size, requestedFilters, decodeUrgency)
    }
    // A page turned to shows whole at once, so its bands upload while it waits beside the one shown rather than all
    // in the turn's first frame, which would hold up the turn
    LaunchedEffect(fitted) { fitted?.uploadAhead() }
    val zoomed = remember(image, layout) { ZoomedTiles(image, layout) }
    DisposableEffect(zoomed) { onDispose { zoomed.clear() } }
    val currentView by rememberUpdatedState(view)
    LaunchedEffect(zoomed, boxSize, filters, version) { zoomed.follow({ currentView() }, boxSize, filters) }
    if (enhancer != null) {
        LaunchedEffect(image, layout, enhancer) {
            // The box is laid out at the page's fitted size and zoom only magnifies it, so zooming in never enhances
            val laidOut = snapshotFlow { boxSize }.first { it.width > 0 }
            enhancer.enhance(image, laidOut.width.toFloat() / layout.displayedSize(image.size).width)
        }
    }
    PreviewUntilDrawn(preview, image, layout, drawn = fitted != null, modifier)
    val paint = rememberPageImagePaint()
    Canvas(modifier.onSizeChanged { boxSize = it }) {
        fitted?.let { drawRendered(it, paint) }
        with(zoomed) { draw(paint) }
    }
}
