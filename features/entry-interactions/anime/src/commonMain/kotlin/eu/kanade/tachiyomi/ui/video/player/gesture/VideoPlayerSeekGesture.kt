package eu.kanade.tachiyomi.ui.video.player.gesture

import eu.kanade.tachiyomi.ui.video.player.playback.coerceToPlaybackDuration
import kotlin.math.abs

internal enum class VideoPlayerSeekDirection {
    Backward,
    Forward,
}

internal data class VideoPlayerSeekFeedbackState(
    val direction: VideoPlayerSeekDirection,
    /** How far the burst has moved the position, which a seek clamped at either end leaves short of its steps. */
    val totalMs: Long,
    /** Where the seek landed. */
    val positionMs: Long,
    val hidePlayerChrome: Boolean,
    val sequence: Long,
)

internal fun resolveVideoPlayerSeekDirectionFromTap(
    tapX: Float,
    viewportWidth: Float,
): VideoPlayerSeekDirection? {
    return when {
        viewportWidth <= 0f -> null
        tapX <= viewportWidth / 3f -> VideoPlayerSeekDirection.Backward
        tapX >= viewportWidth * 2f / 3f -> VideoPlayerSeekDirection.Forward
        else -> null
    }
}

internal fun resolveVideoPlayerSeekPosition(
    positionMs: Long,
    durationMs: Long,
    direction: VideoPlayerSeekDirection,
    stepSeconds: Int,
): Long {
    val stepMs = stepSeconds * 1_000L
    val deltaMs = when (direction) {
        VideoPlayerSeekDirection.Backward -> -stepMs
        VideoPlayerSeekDirection.Forward -> stepMs
    }
    return (positionMs + deltaMs).coerceToPlaybackDuration(durationMs)
}

/** What to show of a seek from [fromMs] to [toMs]; one the same way while [previousState] still shows adds to it. */
internal fun nextVideoPlayerSeekFeedbackState(
    previousState: VideoPlayerSeekFeedbackState?,
    direction: VideoPlayerSeekDirection,
    fromMs: Long,
    toMs: Long,
    hidePlayerChrome: Boolean,
    sequence: Long,
): VideoPlayerSeekFeedbackState = VideoPlayerSeekFeedbackState(
    direction = direction,
    totalMs = (previousState?.takeIf { it.direction == direction }?.totalMs ?: 0L) + abs(toMs - fromMs),
    positionMs = toMs,
    hidePlayerChrome = hidePlayerChrome,
    sequence = sequence,
)
