package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import app.katari.presentation.kit.surface.ArtworkTone
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.toBitmap
import eu.kanade.tachiyomi.data.coil.argbPixels
import eu.kanade.tachiyomi.data.coil.readableOnCpu
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryCover
import tachiyomi.domain.entry.model.asEntryCover

/** A cover's light and shade once loading it ended; [tone] is null when there is no cover or it didn't load. */
internal class LoadedCoverTone(val tone: ArtworkTone?)

/** [entry]'s cover as a backdrop prints it, or null while it loads. */
@Composable
internal fun rememberCoverTone(entry: Entry): LoadedCoverTone? {
    val context = LocalPlatformContext.current
    val cover = entry.asEntryCover()
    val loaded by produceState<LoadedCoverTone?>(null, context, cover) {
        value = LoadedCoverTone(context.coverTone(cover))
    }
    return loaded
}

private suspend fun PlatformContext.coverTone(cover: EntryCover): ArtworkTone? = withIOContext {
    val request = ImageRequest.Builder(this@coverTone)
        .data(cover)
        .size(TONE_SIZE)
        // Covers on screen must not be drawn from this small copy
        .memoryCacheKeyExtra(MEMORY_CACHE_PRESENTATION, TONE_PRESENTATION)
        .readableOnCpu()
        .build()
    val bitmap = SingletonImageLoader.get(this@coverTone).execute(request).image?.toBitmap()
        ?: return@withIOContext null
    ArtworkTone(bitmap.argbPixels(), bitmap.width, bitmap.height)
}

private const val TONE_SIZE = 160
private const val MEMORY_CACHE_PRESENTATION = "presentation"
private const val TONE_PRESENTATION = "tone"
