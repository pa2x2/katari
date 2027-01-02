package eu.kanade.tachiyomi.ui.video.player.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import app.katari.entry.interactions.player.AnimePlayerMediaControls
import app.katari.entry.interactions.player.AnimePlayerPictureInPictureWindow
import app.katari.entry.interactions.settings.AnimePlayerDevicePreferences
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.ui.video.player.audio.SoundOutput
import eu.kanade.tachiyomi.ui.video.player.brightness.PlayerOwnBrightness
import eu.kanade.tachiyomi.ui.video.player.gesture.PointerVideoPlayerInput
import eu.kanade.tachiyomi.ui.video.player.mediacontrols.DesktopMediaControls
import eu.kanade.tachiyomi.ui.video.player.pip.WindowPictureInPicture
import eu.kanade.tachiyomi.ui.video.player.surface.DesktopVideoSurfaces
import eu.kanade.tachiyomi.ui.video.player.volume.PlayerOwnVolume
import kotlinx.coroutines.flow.flowOf

/**
 * The player's desktop side: the mouse and keyboard, a volume and a dimmed picture of the player's own, a
 * picture-in-picture window of the app's, and the desktop's media controls.
 */
@Inject
internal class DesktopVideoPlayerPlatform(
    private val devicePreferences: AnimePlayerDevicePreferences,
    private val pictureInPictureWindow: AnimePlayerPictureInPictureWindow,
    private val systemMediaControls: AnimePlayerMediaControls,
) : VideoPlayerPlatform {
    @Composable
    override fun rememberParts(visit: VideoPlayerVisit): VideoPlayerParts {
        val stage = checkNotNull(visit.stage) { "The player shows in the app's window" }
        val close = { visit.navigation().close() }
        val mediaControls = remember(visit) { DesktopMediaControls(systemMediaControls, visit.scope, stage, close) }
        DisposableEffect(mediaControls) {
            onDispose(mediaControls::release)
        }
        return remember(visit, mediaControls) {
            val volume = PlayerOwnVolume(devicePreferences)
            VideoPlayerParts(
                input = PointerVideoPlayerInput(DesktopVideoSurfaces),
                surfaces = DesktopVideoSurfaces,
                pictureInPicture = WindowPictureInPicture(pictureInPictureWindow, stage, close),
                mediaControls = mediaControls,
                volume = volume,
                volumeControl = volume,
                brightness = PlayerOwnBrightness(devicePreferences),
                // mpv doesn't say which device its automatic output went to, so the computer keeps one timing (D004)
                soundOutputs = flowOf(SoundOutput(key = "computer", name = null)),
                orientation = null,
                mpvAddon = null,
            )
        }
    }
}
