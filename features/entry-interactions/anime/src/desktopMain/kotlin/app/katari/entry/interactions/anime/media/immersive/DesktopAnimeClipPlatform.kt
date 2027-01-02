package app.katari.entry.interactions.anime.media.immersive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import app.katari.entry.interactions.settings.AnimePlayerDevicePreferences
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.ui.video.player.mediacontrols.VideoMetadata
import eu.kanade.tachiyomi.ui.video.player.surface.DesktopVideoSurfaces
import tachiyomi.core.common.preference.Preference

/**
 * The desktop's feed clips: they take the mouse and keys, play at the player's own volume, and the shown one is in the
 * desktop's media controls ([ClipMediaControls]).
 */
internal class DesktopAnimeClipPlatform(
    override val input: PointerAnimeClipInput,
    devicePreferences: AnimePlayerDevicePreferences,
    private val mediaControls: ClipMediaControls,
) : AnimeClipPlatform {
    override val surfaces = DesktopVideoSurfaces

    override val playerVolume: Preference<Int> = devicePreferences.volumePercent

    @Composable
    override fun MediaControls(player: VideoPlayer, metadata: VideoMetadata, target: AnimeClipInputTarget) {
        DisposableEffect(player, metadata, target) {
            val shown = mediaControls.show(player, metadata, target)
            onDispose(shown::close)
        }
    }

    @Composable
    override fun UnmuteOnVolumeRaise(active: Boolean, muted: Boolean, onUnmute: () -> Unit) = Unit
}
