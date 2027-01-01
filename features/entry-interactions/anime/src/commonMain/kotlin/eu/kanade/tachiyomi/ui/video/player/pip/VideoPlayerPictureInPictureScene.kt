package eu.kanade.tachiyomi.ui.video.player.pip

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerInputTarget
import eu.kanade.tachiyomi.ui.video.player.playback.VideoPlayerPlaybackSnapshot

/**
 * What the watch screen hands a picture-in-picture window of the player's own: the episode's [player], whose picture
 * the window draws fitted, the [input] its buttons and keys act through, and what the screen draws over the picture
 * there: the [subtitles], sized for the window, the extra dim's dark layer ([pictureDim], as
 * [eu.kanade.tachiyomi.ui.video.player.brightness.VideoPlayerBrightness.pictureDim]) and the [endScreen], small, while
 * [endScreenVisible]. [title] names the series and episode; [starting] holds until the episode's first frame.
 */
internal class VideoPlayerPictureInPictureScene(
    val player: VideoPlayer,
    val input: VideoPlayerInputTarget,
    val snapshot: VideoPlayerPlaybackSnapshot,
    val title: String,
    val starting: Boolean,
    val endScreenVisible: Boolean,
    val subtitles: @Composable (Modifier) -> Unit,
    val pictureDim: Float,
    val endScreen: @Composable (Modifier) -> Unit,
)
