package eu.kanade.tachiyomi.ui.video.player.surface

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.video.engine.spi.player.VideoPlayer
import tachiyomi.domain.entry.model.PictureFraming

/** Draws the players' pictures, as the platform's engines hand them over. */
internal interface VideoSurfaces {
    /**
     * [player]'s picture: that of a video of [aspectRatio] placed as [framing] asks, on the media colour. Both are read
     * outside composition, so a pinch's every move reaches the picture without composing it again.
     */
    @Composable
    fun Picture(player: VideoPlayer, framing: () -> PictureFraming, aspectRatio: () -> Float?, modifier: Modifier)

    /** The seek preview's picture, a small one that is clipped and moved with the popup around it. */
    @Composable
    fun SeekPreview(player: VideoPlayer, modifier: Modifier)
}
