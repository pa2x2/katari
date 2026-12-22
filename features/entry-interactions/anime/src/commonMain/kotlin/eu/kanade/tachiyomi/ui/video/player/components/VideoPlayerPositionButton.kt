package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import app.katari.core.common.time.formatPlaybackTimestamp
import app.katari.entry.viewer.chrome.ui.pointer.mediaControl
import app.katari.presentation.kit.button.ContentButton
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.tachiyomi.ui.video.player.playback.coerceToPlaybackDuration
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
    PlaybackTimeButton(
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

/**
 * [text] as a button; [onClick] is announced as [onClickLabel]. It keeps the width of [widest], the longest [text] it
 * can show, such as the duration, so the timeline beside it doesn't shift as the time runs.
 */
@Composable
private fun PlaybackTimeButton(
    text: String,
    widest: String,
    onClick: () -> Unit,
    onClickLabel: String,
    modifier: Modifier = Modifier,
) {
    ContentButton(
        onClick = onClick,
        // Outer semantics apply after the button's own click semantics, so this replaces its unlabelled action.
        modifier = modifier
            .heightIn(min = KatariTheme.sizes.touchTargetLarge)
            .semantics {
                onClick(label = onClickLabel) {
                    onClick()
                    true
                }
            },
    ) {
        Box(modifier = Modifier.padding(horizontal = KatariTheme.spacing.s), contentAlignment = Alignment.CenterEnd) {
            Text(text = text, role = TextRole.Label, tone = ContentTone.OnMedia, maxLines = 1)
            Text(
                text = widest,
                role = TextRole.Label,
                tone = ContentTone.OnMedia,
                maxLines = 1,
                modifier = Modifier.alpha(0f).clearAndSetSemantics { },
            )
        }
    }
}
