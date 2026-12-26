package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalAccessibilityManager
import kotlinx.coroutines.delay

/**
 * How long a notice stays over the video, by what missing it costs. The long one is shorter than a snackbar's, as it
 * covers the picture.
 */
internal enum class VideoPlayerNoticeStay(val millis: Long) {
    /** Nothing is lost by missing it: seeking or the player's settings do the same as its button. */
    Short(4_000L),

    /** It says that something went wrong, or offers what the person wouldn't find or get back without it. */
    Long(8_000L),
}

/** Takes [notice] down with [onTimeout] once it has stayed as long as [stay] says; a new notice stays its whole time. */
@Composable
internal fun VideoPlayerNoticeTimeout(notice: Any, stay: VideoPlayerNoticeStay, onTimeout: () -> Unit) {
    val currentOnTimeout by rememberUpdatedState(onTimeout)
    val millis = timeToAct(stay.millis)
    LaunchedEffect(notice, millis) {
        delay(millis)
        currentOnTimeout()
    }
}

/** [millis], or longer when the person asked their device to give them more time to act. */
@Composable
internal fun timeToAct(millis: Long): Long = LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(
    originalTimeoutMillis = millis,
    containsIcons = true,
    containsText = true,
    containsControls = true,
) ?: millis
