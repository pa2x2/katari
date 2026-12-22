package app.katari.entry.interactions.manga.reader.image.layout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import app.katari.entry.interactions.manga.reader.image.source.PageImage

/**
 * Draws the [preview] a page showed while it arrived in the place of its opened [image], in [layout], until the image
 * itself is [drawn]: it is decoded for the screen only once it is laid out, and the page would be blank until then.
 *
 * The preview is the one given when the image is first composed, since the page lets go of its own as soon as the image
 * opens. It is let go of here once the image is drawn, as it can hold as many pixels as the page.
 */
@Composable
internal fun PreviewUntilDrawn(
    preview: ImageBitmap?,
    image: PageImage,
    layout: PageImageLayout,
    drawn: Boolean,
    modifier: Modifier = Modifier,
) {
    var kept by remember(image) { mutableStateOf(preview) }
    LaunchedEffect(image, drawn) { if (drawn) kept = null }
    if (!drawn) kept?.let { PageBitmap(it, image.fileSize, layout, modifier, image.bounds) }
}
