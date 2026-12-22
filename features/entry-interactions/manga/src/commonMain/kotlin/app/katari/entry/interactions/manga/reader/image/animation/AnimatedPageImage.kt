package app.katari.entry.interactions.manga.reader.image.animation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import app.katari.core.image.animation.AnimatedImagePlayback
import app.katari.core.image.animation.AnimationVisibility
import app.katari.core.image.asImageBitmap
import app.katari.core.image.progressive.ProgressiveImageDecodeOptions
import app.katari.entry.interactions.manga.reader.image.layout.PageBitmap
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.layout.PreviewUntilDrawn
import app.katari.entry.interactions.manga.reader.image.source.PageImage

/**
 * Plays an animated page [image] in [layout], stretched over the composable's size, from its first frame on while
 * [visibility] plays. Calls [onFailed] when the image holds no frame the decoder can show. [preview], what the page
 * showed while it arrived, is drawn until the first frame.
 */
@Composable
internal fun AnimatedPageImage(
    image: PageImage.Animated,
    layout: PageImageLayout,
    preview: ImageBitmap?,
    displayProfile: ByteArray?,
    visibility: AnimationVisibility,
    onFailed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var frame by remember(image) { mutableStateOf<ImageBitmap?>(null) }
    val currentOnFailed by rememberUpdatedState(onFailed)
    LaunchedEffect(image, displayProfile) {
        val playback = AnimatedImagePlayback(
            bytes = image.bytes,
            options = ProgressiveImageDecodeOptions(displayProfile = displayProfile),
        )
        val played = playback.play(visibility) { frame = it.asImageBitmap() }
        if (!played) currentOnFailed()
    }
    PreviewUntilDrawn(preview, image, layout, drawn = frame != null, modifier)
    frame?.let { PageBitmap(it, image.size, layout, modifier) }
}
