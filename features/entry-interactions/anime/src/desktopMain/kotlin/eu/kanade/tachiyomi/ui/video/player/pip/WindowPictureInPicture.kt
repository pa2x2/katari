package eu.kanade.tachiyomi.ui.video.player.pip

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.player.AnimePlayerPictureInPictureWindow
import app.katari.entry.interactions.player.AnimePlayerPlacement
import app.katari.entry.interactions.player.AnimePlayerStage
import eu.kanade.tachiyomi.ui.video.player.playback.VideoPlayerPlaybackSnapshot

/**
 * Desktop's picture-in-picture (D009): the player goes on in a window of the app's own ([window]), and the screen
 * hands that window the picture, its subtitles and the end screen, while the player itself stays where it was
 * composed. Only the picture moves: the same player and stream play on, and come back to the main window as they are.
 * The screen's own previous and next episode actions serve the window's buttons, through the scene's input.
 */
internal class WindowPictureInPicture(
    private val window: AnimePlayerPictureInPictureWindow,
    private val stage: AnimePlayerStage,
    private val close: () -> Unit,
) : VideoPlayerPictureInPicture {
    override val isInPictureInPictureMode: Boolean
        get() = stage.placement == AnimePlayerPlacement.PictureInPicture

    override val showsButton = true

    override val drawsOwnWindow = true

    override var latestSnapshot = VideoPlayerPlaybackSnapshot()

    override fun onPlaybackSnapshot(snapshot: VideoPlayerPlaybackSnapshot) {
        latestSnapshot = snapshot
    }

    override fun setEpisodeNavigation(onPreviousEpisode: (() -> Unit)?, onNextEpisode: (() -> Unit)?) = Unit

    override fun enterFromControls() = stage.enterPictureInPicture()

    // The system never enters it by itself
    override fun stayOutUntilBack() = Unit

    @Composable
    override fun Window(scene: VideoPlayerPictureInPictureScene) {
        if (!isInPictureInPictureMode) return
        window.Window(
            title = scene.title,
            aspectRatio = scene.input.videoAspectRatio,
            onDoubleClick = stage::bringToMainWindow,
            onCloseRequest = close,
        ) {
            PictureInPictureContent(scene, onReturn = stage::bringToMainWindow, onClose = close)
        }
    }
}
