package app.katari.entry.interactions.manga.reader.image.strips

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import app.katari.entry.interactions.manga.reader.image.enhancement.PageEnhancer
import app.katari.entry.interactions.manga.reader.image.filter.LocalPageFilters
import app.katari.entry.interactions.manga.reader.image.filter.PageFilters
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.layout.PreviewUntilDrawn
import app.katari.entry.interactions.manga.reader.image.layout.displayedSize
import app.katari.entry.interactions.manga.reader.image.layout.rememberPageImagePaint
import app.katari.entry.interactions.manga.reader.image.render.RenderedPage
import app.katari.entry.interactions.manga.reader.image.render.decodeAtWidth
import app.katari.entry.interactions.manga.reader.image.render.drawRendered
import app.katari.entry.interactions.manga.reader.image.render.rememberRenderedPage
import app.katari.entry.interactions.manga.reader.image.source.PageImage

/**
 * Draws a still page [image] in [layout], stretched over the composable's size, rendered through the [LocalPageFilters]
 * once for [width], the page's width on screen in pixels, and again once an enhanced version of the image is shown, or
 * taken from [prepared] when it has one rendered for those already. [onFailed] is told when the image can't be decoded.
 * [enhancer] enhances the image, null while enhancement is off. [decodeUrgency] ranks the page's decode against other
 * pages', lowest first. The caller sizes the composable to the displayed page's aspect ratio and calls it in a
 * box: [preview], what the page showed while it arrived, is drawn behind until the first rendering.
 *
 * The width comes from the caller rather than from measuring: a page composed ahead of the screen is not measured
 * again until it scrolls in, so a decode waiting for its size would start only once the page is already in view.
 */
@Composable
internal fun StripPageImage(
    image: PageImage.Still,
    layout: PageImageLayout,
    preview: ImageBitmap?,
    width: Int,
    onFailed: () -> Unit,
    enhancer: PageEnhancer?,
    decodeUrgency: () -> Int,
    modifier: Modifier = Modifier,
    prepared: suspend (PageFilters) -> RenderedPage? = { null },
) {
    val filters = LocalPageFilters.current
    val version by image.version.collectAsState()
    val request = Triple(width, filters, version).takeIf { width > 0 }
    val rendered = rememberRenderedPage(image, layout, request, onFailed) { (requestedWidth, requestedFilters, shown) ->
        // Pages are prepared ahead from their own pixels
        (if (!shown.enhanced) prepared(requestedFilters) else null)
            ?: image.decodeAtWidth(layout, requestedWidth, requestedFilters, decodeUrgency)
    }
    if (enhancer != null) {
        LaunchedEffect(image, layout, width, enhancer) {
            if (width > 0) enhancer.enhance(image, width.toFloat() / layout.displayedSize(image.size).width)
        }
    }
    PreviewUntilDrawn(preview, image, layout, drawn = rendered != null, modifier)
    val paint = rememberPageImagePaint()
    Canvas(modifier) { rendered?.let { drawRendered(it, paint) } }
}
