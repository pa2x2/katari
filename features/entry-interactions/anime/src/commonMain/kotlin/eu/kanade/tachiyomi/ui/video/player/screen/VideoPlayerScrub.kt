package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerSeekDirection
import eu.kanade.tachiyomi.ui.video.player.pip.VideoPlayerPictureInPicture
import eu.kanade.tachiyomi.ui.video.player.playback.coerceToPlaybackDuration

/**
 * Moving the playback position by dragging along the timeline, or by keys ([step]). While it lasts the timeline shows
 * the target and the seek preview follows it; finishing seeks there.
 */
@Stable
internal class VideoPlayerScrub(
    private val ui: VideoPlayerWatchUiState,
    private val seekPreview: VideoPlayerSeekPreviewSession,
    private val pictureInPicture: VideoPlayerPictureInPicture,
    private val player: VideoPlayer,
) {
    fun start() {
        ui.registerControllerInteraction(true)
        ui.isScrubbing = true
        ui.scrubPositionMs = ui.playbackSnapshot.positionMs
        seekPreview.onScrubStarted(
            positionMs = ui.playbackSnapshot.positionMs,
            durationMs = ui.playbackSnapshot.durationMs,
        )
    }

    fun moveTo(positionMs: Long) {
        val targetPositionMs = positionMs.coerceToPlaybackDuration(ui.playbackSnapshot.durationMs)
        ui.scrubPositionMs = targetPositionMs
        seekPreview.onScrubPositionChange(targetPositionMs, ui.playbackSnapshot.durationMs)
    }

    /** Moves [seekStepSeconds] in [direction], or while a key is [held] at a speed that crosses any video as fast. */
    fun step(direction: VideoPlayerSeekDirection, seekStepSeconds: Int, held: Boolean) {
        val durationMs = ui.playbackSnapshot.durationMs
        if (durationMs <= 0L) return
        if (!ui.isScrubbing) start()
        val stepMs = if (held) durationMs / HELD_STEPS_ACROSS else seekStepSeconds * 1_000L
        moveTo(ui.scrubPositionMs + if (direction == VideoPlayerSeekDirection.Forward) stepMs else -stepMs)
    }

    fun finish() {
        val targetPositionMs = ui.scrubPositionMs.coerceToPlaybackDuration(ui.playbackSnapshot.durationMs)
        ui.isScrubbing = false
        seekPreview.onScrubFinished()
        ui.scrubPositionMs = targetPositionMs
        ui.playbackSnapshot = ui.playbackSnapshot.copy(positionMs = targetPositionMs)
        pictureInPicture.latestSnapshot = ui.playbackSnapshot
        player.seekTo(targetPositionMs)
        ui.registerControllerInteraction(true)
    }
}

// Android repeats a held key 20 times a second, which takes 20 seconds from end to end
private const val HELD_STEPS_ACROSS = 400

@Composable
internal fun rememberVideoPlayerScrub(
    ui: VideoPlayerWatchUiState,
    seekPreview: VideoPlayerSeekPreviewSession,
    pictureInPicture: VideoPlayerPictureInPicture,
    player: VideoPlayer,
): VideoPlayerScrub = remember(ui, seekPreview, pictureInPicture, player) {
    VideoPlayerScrub(ui, seekPreview, pictureInPicture, player)
}
