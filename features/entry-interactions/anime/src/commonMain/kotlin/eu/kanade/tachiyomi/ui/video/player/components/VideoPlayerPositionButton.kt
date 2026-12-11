package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.viewer.chrome.ui.pointer.mediaControl
import app.katari.presentation.kit.control.MediaPosition
import eu.kanade.tachiyomi.ui.video.player.playback.coerceToPlaybackDuration
import eu.kanade.tachiyomi.ui.video.player.playback.formatPlaybackTimestamp
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The playback time at the start of the timeline: the position, or the time left while [showsRemainingTime], which a
 * click switches. The duration shows at the timeline's other end.
 */
@Composable
internal fun VideoPlayerPositionButton(
    positionMs: Long,
    durationMs: Long,
    showsRemainingTime: Boolean,
    onToggleRemainingTime: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val effectiveDurationMs = durationMs.coerceAtLeast(0L)
    val clampedPositionMs = positionMs.coerceToPlaybackDuration(effectiveDurationMs)
    val remaining = showsRemainingTime && effectiveDurationMs > 0L
    val duration = videoPlayerDurationLabel(effectiveDurationMs)
    MediaPosition(
        text = if (remaining) {
            "−${formatPlaybackTimestamp(effectiveDurationMs - clampedPositionMs)}"
        } else {
            formatPlaybackTimestamp(clampedPositionMs)
        },
        widest = if (remaining) "−$duration" else duration,
        onClick = onToggleRemainingTime,
        onClickLabel = stringResource(
            if (showsRemainingTime) {
                MR.strings.anime_playback_show_elapsed_time
            } else {
                MR.strings.anime_playback_show_remaining_time
            },
        ),
        modifier = modifier.mediaControl(),
    )
}
