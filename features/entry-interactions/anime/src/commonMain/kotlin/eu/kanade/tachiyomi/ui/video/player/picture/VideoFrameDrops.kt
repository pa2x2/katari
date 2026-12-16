package eu.kanade.tachiyomi.ui.video.player.picture

import app.katari.video.engine.spi.player.VideoPlayer
import kotlinx.coroutines.delay

/**
 * Returns once the player has kept dropping frames as it plays: more in each of [STEADY_SLICES] slices of
 * [SLICE_MS] in a row. A slice paused, stalled or without a drop starts the count over, so a seek's or a stall's few
 * drops never add up to it.
 */
internal suspend fun VideoPlayer.awaitSteadyFrameDrops() {
    var last = state.value.droppedFrames
    var slices = 0
    while (slices < STEADY_SLICES) {
        delay(SLICE_MS)
        val now = state.value
        slices = if (now.isPlaying && now.droppedFrames > last) slices + 1 else 0
        last = now.droppedFrames
    }
}

private const val SLICE_MS = 2_000L

// 10 s of drops (D025)
private const val STEADY_SLICES = 5
