package app.katari.entry.interactions.anime.media.immersive

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * How the viewer acts on a clip in the immersive feed, which a platform picks by what it is used with: touch
 * ([TouchAnimeClipInput]) or a mouse and keys ([PointerAnimeClipInput]).
 */
internal interface AnimeClipInput {
    /** Takes the input for [target] over the clip's picture, and the keys while this is composed. */
    @Composable
    fun over(target: AnimeClipInputTarget): Modifier
}
