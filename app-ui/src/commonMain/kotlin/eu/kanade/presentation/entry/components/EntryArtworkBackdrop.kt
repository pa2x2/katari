package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import app.katari.presentation.kit.surface.ArtworkBackdrop
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.tachiyomi.data.coil.SourceImage
import tachiyomi.domain.entry.model.Entry

/** [entry]'s background picture, or its cover when it has none, laid faintly behind its cover and title. */
@Composable
internal fun EntryArtworkBackdrop(
    entry: Entry,
    modifier: Modifier = Modifier,
    bleed: PaddingValues = PaddingValues(),
) {
    ArtworkBackdrop(modifier = modifier, bleed = bleed) { imageModifier ->
        AsyncImage(
            model = ImageRequest.Builder(LocalPlatformContext.current)
                .data(entry.backgroundUrl?.let { SourceImage(entry.source, it) } ?: entry)
                // The cover above decodes this image at its own size at the same moment. In a shared memory cache
                // entry, whichever decode finished last would be what later covers of this entry are drawn from,
                // such as the merge sheet's, so they would differ from one visit to the next.
                .memoryCacheKeyExtra(MEMORY_CACHE_PRESENTATION, BACKDROP_PRESENTATION)
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = imageModifier,
        )
    }
}

private const val MEMORY_CACHE_PRESENTATION = "presentation"
private const val BACKDROP_PRESENTATION = "backdrop"
