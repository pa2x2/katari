package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.core.common.time.formatPlaybackTimestamp
import app.katari.entry.viewer.chrome.ui.pointer.mediaControl
import app.katari.presentation.kit.control.MediaMarkedSpan
import app.katari.presentation.kit.control.MediaTimeline
import app.katari.presentation.kit.control.MediaTimelineKeys
import app.katari.presentation.kit.surface.Pill
import app.katari.presentation.kit.surface.SurfaceContainer
import eu.kanade.tachiyomi.source.entry.PlaybackMarker
import eu.kanade.tachiyomi.ui.video.player.markers.VideoPlayerChapterName
import eu.kanade.tachiyomi.ui.video.player.playback.coerceToPlaybackDuration
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToLong

/**
 * The player's timeline: the bar with its marked parts, and the frame at the scrubbed or hovered position floating
 * above it.
 */
@Composable
internal fun VideoPlayerTimeline(
    positionMs: Long,
    durationMs: Long,
    bufferedPositionMs: Long,
    isScrubbing: Boolean,
    seekPreviewState: VideoPlayerSeekPreviewState?,
    seekPreviewPicture: (@Composable (Modifier) -> Unit)?,
    seekPreviewAspectRatio: Float?,
    onScrubStarted: () -> Unit,
    onScrubPositionChange: (Long) -> Unit,
    onScrubFinished: () -> Unit,
    markerBoundariesMs: List<Long> = emptyList(),
    markedParts: List<PlaybackMarker> = emptyList(),
    /** Where a mouse hovers over the bar, null once it leaves; null where nothing hovers. */
    onHover: ((Long?) -> Unit)? = null,
    /** A position a mouse hovers at, previewed as scrubbing is. */
    hoverPositionMs: Long? = null,
    /** The name of the part at a position, given with the hovered or scrubbed one's preview. */
    partAt: (Long) -> VideoPlayerChapterName? = { null },
    keys: MediaTimelineKeys? = null,
    modifier: Modifier = Modifier,
) {
    val effectiveDurationMs = durationMs.coerceAtLeast(0L)
    val clampedPositionMs = positionMs.coerceToPlaybackDuration(effectiveDurationMs)
    val hoverMs = hoverPositionMs?.takeIf { !isScrubbing && effectiveDurationMs > 0L }
    // The frame at the scrubbed or hovered position floats above the bar, over the picture
    val previewMs = when {
        isScrubbing && seekPreviewState?.visible == true -> clampedPositionMs
        else -> hoverMs
    }
    val previewPartName = previewMs?.let(partAt)?.text()

    MediaTimeline(
        played = clampedPositionMs.fractionOf(effectiveDurationMs),
        buffered = bufferedPositionMs.coerceToPlaybackDuration(effectiveDurationMs).fractionOf(effectiveDurationMs),
        scrubbing = isScrubbing,
        onScrubStart = onScrubStarted,
        onScrub = { onScrubPositionChange(playbackPositionAt(it, effectiveDurationMs)) },
        onScrubEnd = onScrubFinished,
        positionDescription = stringResource(
            MR.strings.amount_of_total,
            formatPlaybackTimestamp(clampedPositionMs),
            videoPlayerDurationLabel(effectiveDurationMs),
        ),
        enabled = effectiveDurationMs > 0L,
        segmentBoundaries = markerBoundariesMs.map { it.fractionOf(effectiveDurationMs) },
        markedSpans = markedParts.map { part ->
            MediaMarkedSpan(
                start = part.startMs.fractionOf(effectiveDurationMs),
                end = part.endMs.fractionOf(effectiveDurationMs),
            )
        },
        onHover = onHover?.let { hover ->
            { fraction -> hover(fraction?.let { playbackPositionAt(it, effectiveDurationMs) }) }
        },
        previewAt = previewMs?.fractionOf(effectiveDurationMs),
        preview = previewMs?.let { at ->
            {
                VideoPlayerSeekPreview(
                    positionMs = at,
                    previewState = seekPreviewState,
                    previewPicture = seekPreviewPicture,
                    previewAspectRatio = seekPreviewAspectRatio,
                    chapterName = previewPartName,
                )
            }
        },
        modifier = modifier.mediaControl(),
        keys = keys,
    )
}

/** The length shown at the timeline's end, or a placeholder until it is known. */
internal fun videoPlayerDurationLabel(durationMs: Long): String =
    if (durationMs > 0L) formatPlaybackTimestamp(durationMs) else "--:--"

/**
 * The slim timeline of a clip in the immersive feed, across the clip's width as in Reels and Shorts: thicker, with its
 * thumb, while dragged, and pulsing while the clip is [waiting] for its video. The time shows over the bar only where
 * it is dragged or a mouse hovers. Scrubbing moves only the shown time; the clip seeks when it is let go.
 */
@Composable
internal fun VideoPlayerCompactTimeline(
    positionMs: Long,
    durationMs: Long,
    bufferedPositionMs: Long,
    waiting: Boolean,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val effectiveDurationMs = durationMs.coerceAtLeast(0L)
    var isScrubbing by remember(effectiveDurationMs) { mutableStateOf(false) }
    var scrubPositionMs by remember(effectiveDurationMs) { mutableStateOf(positionMs) }
    val displayedPositionMs = if (isScrubbing) scrubPositionMs else positionMs
    var hoverMs by remember(effectiveDurationMs) { mutableStateOf<Long?>(null) }
    val durationLabel = videoPlayerDurationLabel(effectiveDurationMs)
    val shownTimeMs = when {
        isScrubbing -> scrubPositionMs
        effectiveDurationMs > 0L -> hoverMs
        else -> null
    }

    MediaTimeline(
        played = displayedPositionMs.fractionOf(effectiveDurationMs),
        buffered = bufferedPositionMs.fractionOf(effectiveDurationMs),
        scrubbing = isScrubbing,
        onScrubStart = { isScrubbing = true },
        onScrub = { scrubPositionMs = playbackPositionAt(it, effectiveDurationMs) },
        onScrubEnd = {
            onSeek(scrubPositionMs)
            isScrubbing = false
        },
        modifier = modifier.fillMaxWidth(),
        positionDescription = stringResource(
            MR.strings.amount_of_total,
            formatPlaybackTimestamp(displayedPositionMs),
            durationLabel,
        ),
        enabled = effectiveDurationMs > 0L,
        compact = true,
        waiting = waiting,
        onHover = { fraction -> hoverMs = fraction?.let { playbackPositionAt(it, effectiveDurationMs) } },
        previewAt = shownTimeMs?.fractionOf(effectiveDurationMs),
        preview = shownTimeMs?.let { at ->
            {
                Pill(
                    text = "${formatPlaybackTimestamp(at)} / $durationLabel",
                    container = SurfaceContainer.MediaScrim,
                )
            }
        },
    )
}

private fun Long.fractionOf(durationMs: Long): Float = if (durationMs > 0L) toFloat() / durationMs else 0f

private fun playbackPositionAt(fraction: Float, durationMs: Long): Long =
    (durationMs * fraction).roundToLong().coerceToPlaybackDuration(durationMs)
