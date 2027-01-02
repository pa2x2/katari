package eu.kanade.tachiyomi.ui.video.player.surface

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.video.engine.spi.player.VideoPlayer
import tachiyomi.domain.entry.model.PictureFraming

internal object DesktopVideoSurfaces : VideoSurfaces {
    @Composable
    override fun Picture(
        player: VideoPlayer,
        framing: () -> PictureFraming,
        aspectRatio: () -> Float?,
        modifier: Modifier,
    ) = VideoSurface(player = player, framing = framing, aspectRatio = aspectRatio, modifier = modifier)

    // Drawn into Compose as the watched picture is, which the popup clips and moves with it
    @Composable
    override fun SeekPreview(player: VideoPlayer, modifier: Modifier) {
        VideoSurface(player = player, framing = { PictureFraming.Fit }, aspectRatio = { null }, modifier = modifier)
    }
}
