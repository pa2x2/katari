package app.katari.entry.interactions.manga.reader.image.render

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.source.PageImage

/**
 * The page [image] shows in [layout] as [render] renders it for [request], kept until a new request's render replaces
 * it; null until the first is rendered, or while [request] is null. [onFailed] is told when the image can't be decoded.
 */
@Composable
internal fun <R : Any> rememberRenderedPage(
    image: PageImage.Still,
    layout: PageImageLayout,
    request: R?,
    onFailed: () -> Unit,
    render: suspend (R) -> RenderedPage?,
): RenderedPage? {
    var rendered by remember(image, layout) { mutableStateOf<RenderedPage?>(null) }
    val currentOnFailed by rememberUpdatedState(onFailed)
    val currentRender by rememberUpdatedState(render)
    LaunchedEffect(image, layout, request) {
        if (request == null) return@LaunchedEffect
        val page = currentRender(request)
        if (page == null) {
            // A closed image is being replaced by the page loading again, not unreadable
            if (!image.isClosed) currentOnFailed()
            return@LaunchedEffect
        }
        val previous = rendered
        rendered = page
        // A frame being drawn, or one the platform renders behind the main thread, may still use the old bands
        if (previous != null) {
            try {
                repeat(FRAMES_BEFORE_RELEASE) { withFrameNanos { } }
            } finally {
                previous.release()
            }
        }
    }
    DisposableEffect(image, layout) { onDispose { rendered?.release() } }
    return rendered
}

internal const val FRAMES_BEFORE_RELEASE = 2
