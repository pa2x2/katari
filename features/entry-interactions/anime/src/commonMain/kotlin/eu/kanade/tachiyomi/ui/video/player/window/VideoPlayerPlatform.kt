package eu.kanade.tachiyomi.ui.video.player.window

import androidx.compose.runtime.Composable
import app.katari.core.common.platform.PlatformFacility
import app.katari.entry.interactions.player.AnimePlayerStage
import app.katari.entry.interactions.viewer.window.ViewerNavigation
import app.katari.entry.interactions.viewer.window.ViewerWindow
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerOrientationRequests
import eu.kanade.tachiyomi.ui.video.player.audio.SoundOutput
import eu.kanade.tachiyomi.ui.video.player.brightness.VideoPlayerBrightness
import eu.kanade.tachiyomi.ui.video.player.engine.MpvAddonEngine
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerInput
import eu.kanade.tachiyomi.ui.video.player.mediacontrols.VideoPlayerMediaControls
import eu.kanade.tachiyomi.ui.video.player.pip.VideoPlayerPictureInPicture
import eu.kanade.tachiyomi.ui.video.player.playback.VideoPlayerPlaybackController
import eu.kanade.tachiyomi.ui.video.player.screen.VideoPlayerSettingBindings
import eu.kanade.tachiyomi.ui.video.player.screen.VideoPlayerVisitState
import eu.kanade.tachiyomi.ui.video.player.surface.SeekPreviewSurface
import eu.kanade.tachiyomi.ui.video.player.volume.VideoPlayerVolume
import eu.kanade.tachiyomi.ui.video.player.volume.VideoPlayerVolumeControl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow

/**
 * What the anime player takes from the platform it plays on. A platform that gives the player a window of its own also
 * pauses and saves the visit's playback when the viewer leaves that window.
 */
@PlatformFacility
internal interface VideoPlayerPlatform {
    /** The parts of [visit], the same ones for as long as this is composed, and let go of as it leaves. */
    @Composable
    fun rememberParts(visit: VideoPlayerVisit): VideoPlayerParts
}

/** One visit to the player, from opening it until it closes, through every episode played in it. */
internal class VideoPlayerVisit(
    val playback: VideoPlayerPlaybackController,
    val settings: VideoPlayerSettingBindings,
    val state: VideoPlayerVisitState,
    val window: ViewerWindow?,
    val stage: AnimePlayerStage?,
    /** On the UI thread, until the visit ends. */
    val scope: CoroutineScope,
    /** Where the player leaves for now, for what outlives the composition it was read in. */
    val navigation: () -> ViewerNavigation,
)

internal class VideoPlayerParts(
    val input: VideoPlayerInput,
    val seekPreviewSurface: SeekPreviewSurface,
    val pictureInPicture: VideoPlayerPictureInPicture,
    val mediaControls: VideoPlayerMediaControls,
    val volume: VideoPlayerVolume,
    /** The volume button and slider in the controls; null where the device's volume is set outside the player. */
    val volumeControl: VideoPlayerVolumeControl?,
    val brightness: VideoPlayerBrightness,
    /** What the sound plays on, each of which keeps an audio timing of its own. */
    val soundOutputs: Flow<SoundOutput>,
    /** Null where the window doesn't turn, as on desktop and a TV, which leaves out the rotate button. */
    val orientation: VideoPlayerOrientationRequests?,
    /** Null where the platform's own engine is mpv, which leaves no engine to choose. */
    val mpvAddon: MpvAddonEngine?,
)
