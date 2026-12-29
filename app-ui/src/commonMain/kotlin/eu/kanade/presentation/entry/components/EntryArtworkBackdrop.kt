package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.surface.ArtworkBackdrop
import app.katari.presentation.kit.surface.ScreentoneBackdrop
import app.katari.presentation.kit.theme.EInkScreen
import app.katari.ui.di.LocalAppUiGraph
import coil3.compose.AsyncImage
import eu.kanade.tachiyomi.data.coil.SourceImage
import tachiyomi.domain.entry.model.Entry
import tachiyomi.presentation.core.util.collectAsState

/**
 * [entry]'s background picture behind its cover and title, or its cover printed in screentone when it has no such
 * picture or it doesn't load. Either is gone at [end], where the title starts, given the backdrop's height in pixels.
 */
@Composable
internal fun EntryArtworkBackdrop(
    entry: Entry,
    barHeight: Dp,
    modifier: Modifier = Modifier,
    bleed: PaddingValues = PaddingValues(),
    end: (height: Int) -> Int = { it / 2 },
) {
    val art = entry.backgroundUrl?.let { SourceImage(entry.source, it) }
    var artFailed by remember(art) { mutableStateOf(false) }
    val eInk by LocalAppUiGraph.current.readerEInkPreferences.screen.collectAsState()
    EInkScreen(on = eInk) {
        if (art != null && !artFailed) {
            ArtworkBackdrop(barHeight = barHeight, modifier = modifier, bleed = bleed, end = end) { imageModifier ->
                AsyncImage(
                    model = art,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onError = { artFailed = true },
                    modifier = imageModifier,
                )
            }
        } else {
            rememberCoverTone(entry)?.let { loaded ->
                ScreentoneBackdrop(loaded.tone, modifier = modifier, bleed = bleed, end = end)
            }
        }
    }
}
