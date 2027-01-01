package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop

private const val PLAYBACK_TOGGLE_VISIBLE_DURATION_MS = 700L

/**
 * Whether to show Play or Pause by itself, which it is for a moment after playback was paused or resumed while
 * [enabled]: when no control on screen shows it. It follows [playWhenReady] rather than the player's own input, as
 * media keys, a headset and the system's media controls go to the player directly.
 */
@Composable
internal fun rememberPlaybackToggleShown(playWhenReady: Boolean, enabled: Boolean): Boolean {
    var shown by remember { mutableStateOf(false) }
    val latestPlayWhenReady by rememberUpdatedState(playWhenReady)
    LaunchedEffect(enabled) {
        shown = false
        if (!enabled) return@LaunchedEffect
        snapshotFlow { latestPlayWhenReady }.drop(1).collectLatest {
            shown = true
            delay(PLAYBACK_TOGGLE_VISIBLE_DURATION_MS)
            shown = false
        }
    }
    return shown
}
