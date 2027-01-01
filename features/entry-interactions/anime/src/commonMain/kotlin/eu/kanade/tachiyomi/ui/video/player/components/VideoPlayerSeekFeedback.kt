package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import app.katari.core.common.time.formatPlaybackTimestamp
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.control.MediaTimelineReadout
import app.katari.presentation.kit.navigation.ViewerPanelArea
import app.katari.presentation.kit.navigation.ViewerPanelEdge
import app.katari.presentation.kit.surface.MediaScrim
import app.katari.presentation.kit.surface.MediaScrimEdge
import app.katari.presentation.kit.surface.OverlayPill
import app.katari.presentation.kit.surface.OverlayStyle
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.tachiyomi.source.entry.PlaybackMarker
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerSeekDirection
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerSeekFeedbackState
import kotlinx.coroutines.delay
import tachiyomi.i18n.*
import tachiyomi.i18n.text.withSign
import tachiyomi.presentation.core.i18n.stringResource

private const val SEEK_FEEDBACK_VISIBLE_DURATION_MS = 900L

/** Ends what shows of [seek] a moment after it, and with it the run of seeks the next one would have added to. */
@Composable
internal fun VideoPlayerSeekDismissal(seek: VideoPlayerSeekFeedbackState?, onDismiss: () -> Unit) {
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(seek?.sequence) {
        if (seek == null) return@LaunchedEffect
        delay(SEEK_FEEDBACK_VISIBLE_DURATION_MS)
        latestOnDismiss()
    }
}

/**
 * The timeline alone, along the bottom of the picture, for a [seek] made while the controls are hidden: its thumb moves
 * from where the seek started to where it landed. [onPlaced] hears where the line and the pill over it are in the
 * window.
 */
@Composable
internal fun VideoPlayerSeekTimeline(
    seek: VideoPlayerSeekFeedbackState,
    durationMs: Long,
    bufferedPositionMs: Long,
    markerBoundariesMs: List<Long>,
    markedParts: List<PlaybackMarker>,
    onPlaced: (line: Rect?, pill: Rect?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = KatariTheme.spacing
    val position = remember {
        val moved = if (seek.direction == VideoPlayerSeekDirection.Forward) seek.totalMs else -seek.totalMs
        Animatable((seek.positionMs - moved).toFloat())
    }
    val motion = KatariTheme.motion.move<Float>()
    LaunchedEffect(seek.positionMs) { position.animateTo(seek.positionMs.toFloat(), motion) }
    val played = position.value.toLong().fractionOf(durationMs)
    val bounds = remember { arrayOfNulls<Rect>(2) }
    fun place(index: Int, at: Rect) {
        bounds[index] = at
        onPlaced(bounds[0], bounds[1])
    }

    MediaScrim(edge = MediaScrimEdge.Bottom, modifier = modifier.fillMaxWidth()) {
        ViewerPanelArea(edge = ViewerPanelEdge.Bottom, modifier = Modifier.padding(top = spacing.xxl * 2)) {
            MediaTimelineReadout(
                played = played,
                buffered = bufferedPositionMs.fractionOf(durationMs),
                modifier = Modifier
                    .padding(horizontal = spacing.m, vertical = spacing.s)
                    .onGloballyPositioned { place(0, it.boundsInWindow()) },
                segmentBoundaries = markerBoundariesMs.map { it.fractionOf(durationMs) },
                markedSpans = markedParts.markedSpans(durationMs),
                previewAt = played,
                preview = {
                    VideoPlayerSeekPill(seek, Modifier.onGloballyPositioned { place(1, it.boundsInWindow()) })
                },
            )
        }
    }
}

/** Where a [seek] landed, if [showsTime], and how far it went, such as 14:12 and −20s. */
@Composable
internal fun VideoPlayerSeekPill(
    seek: VideoPlayerSeekFeedbackState,
    modifier: Modifier = Modifier,
    showsTime: Boolean = true,
) {
    val amount = seekAmount(seek)
    if (amount == null && !showsTime) return
    val spacing = KatariTheme.spacing
    // Without the time it can be over subtitles, whose letters would show through a shade
    val style = if (showsTime) OverlayStyle.Scrim else OverlayStyle.Solid
    OverlayPill(modifier = modifier, style = style, takesPresses = false) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.m, vertical = spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(spacing.s),
        ) {
            if (showsTime) {
                Text(text = formatPlaybackTimestamp(seek.positionMs), role = TextRole.Label, maxLines = 1)
            }
            amount?.let { Text(text = it, role = TextRole.Label, tone = ContentTone.Primary, maxLines = 1) }
        }
    }
}

/** How far [seek] went, such as −20s or +1m 35s; null where it couldn't move, as at the video's start. */
@Composable
private fun seekAmount(seek: VideoPlayerSeekFeedbackState): String? {
    val total = ((seek.totalMs + 500L) / 1_000L).toInt()
    if (total == 0) return null
    val sign = if (seek.direction == VideoPlayerSeekDirection.Forward) '+' else '−'
    val minutes = (total / 60).takeIf { it > 0 }?.let { stringResource(MR.strings.minute_short, it) }
    val seconds = (total % 60).takeIf { it > 0 }?.let { stringResource(MR.strings.seconds_short, it) }
    return withSign(sign, listOfNotNull(minutes, seconds).joinToString(" "))
}
