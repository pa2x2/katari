package eu.kanade.tachiyomi.ui.video.player.stats

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.katari.video.engine.spi.player.VideoPlayer
import app.katari.video.engine.spi.player.VideoSize
import app.katari.video.engine.spi.stats.PlaybackStats
import kotlinx.coroutines.delay

/** What the player says of itself at one moment, with how the figures drawn as graphs went until then. */
internal data class VideoPlayerStatsReading(
    val stats: PlaybackStats,
    val videoSize: VideoSize?,
    val droppedFrames: Long,
    /** How much is loaded past the position playing. */
    val bufferedMs: Long,
    /** The connection's bits per second, oldest first; empty for a stream on the device. */
    val connectionHistory: List<Float>,
    /** [bufferedMs], oldest first. */
    val bufferHistory: List<Float>,
)

/**
 * [player]'s figures, read anew every second while this is composed and the screen shows; null until the first are
 * there. Another player starts its graphs over.
 */
@Composable
internal fun rememberVideoPlayerStatsReading(player: VideoPlayer): State<VideoPlayerStatsReading?> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val reading = remember(player) { mutableStateOf<VideoPlayerStatsReading?>(null) }
    LaunchedEffect(player, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                reading.value = player.readAfter(reading.value)
                delay(READ_EVERY_MS)
            }
        }
    }
    return reading
}

private suspend fun VideoPlayer.readAfter(last: VideoPlayerStatsReading?): VideoPlayerStatsReading {
    val stats = readStats()
    val state = state.value
    val bufferedMs = (state.bufferedPositionMs - currentPositionMs).coerceAtLeast(0L)
    return VideoPlayerStatsReading(
        stats = stats,
        videoSize = state.videoSize,
        droppedFrames = state.droppedFrames,
        bufferedMs = bufferedMs,
        connectionHistory = last?.connectionHistory.orEmpty().followedBy(stats.connectionBitrate),
        bufferHistory = last?.bufferHistory.orEmpty().followedBy(bufferedMs),
    )
}

private fun List<Float>.followedBy(value: Long?): List<Float> =
    if (value == null) this else (this + value.toFloat()).takeLast(HISTORY_READINGS)

private const val READ_EVERY_MS = 1_000L

/** A minute of readings. */
internal const val HISTORY_READINGS = 60
