package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import eu.kanade.tachiyomi.ui.video.player.audio.VideoPlayerAudioTiming
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerNoticePill
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerTimingBar
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerTimingPill
import eu.kanade.tachiyomi.ui.video.player.subtitle.timing.VideoPlayerSubtitleTiming
import eu.kanade.tachiyomi.ui.video.player.timing.VideoPlayerTiming
import eu.kanade.tachiyomi.ui.video.player.timing.signedTimingSeconds
import kotlinx.coroutines.delay
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The subtitle and audio timing over the video, one thing at a time in the same place: the timing bar from Settings'
 * Adjust until it is closed, while what it moves can be set; a pill with the timing a key just set; a pill naming the
 * sound output the sound just moved to, with its timing; and, once the first frame shows, the notice that the episode
 * opened with a subtitle timing, which offers Reset. The bar steps aside while [barCovered], a failure shown in its
 * place, and comes back after; the pills and the notice wait while [statusShown], another notice in theirs.
 * [positionMs] is the playback position now, which the subtitle bar's line marks take.
 */
@Composable
internal fun BoxScope.VideoPlayerTimingOverlays(
    subtitleTiming: VideoPlayerSubtitleTiming,
    audioTiming: VideoPlayerAudioTiming,
    ui: VideoPlayerWatchUiState,
    barCovered: Boolean,
    statusShown: Boolean,
    positionMs: () -> Long,
) {
    val subtitles by subtitleTiming.state.collectAsState()
    val audio by audioTiming.state.collectAsState()
    val keyed = rememberKeyedTiming(ui)

    val notice = subtitleTiming.notice.collectAsState().value?.takeIf { !ui.startupOverlayVisible }
    val outputNotice = audioTiming.outputNotice.collectAsState().value
    // Its time runs only once what shows in its place is gone, so it is seen
    if (notice != null && !statusShown && keyed == null && outputNotice == null) {
        VideoPlayerNoticeTimeout(notice, VideoPlayerNoticeStay.Short, subtitleTiming::dismissNotice)
    }

    val bar = ui.timingBar?.takeIf { !ui.settingsVisible && !barCovered }
    when {
        bar == VideoPlayerTiming.Subtitles && subtitles.adjustable -> VideoPlayerTimingBar(
            timing = bar,
            delayMs = subtitles.delayMs,
            onSet = subtitleTiming::set,
            onStep = subtitleTiming::step,
            lineSyncPositionMs = positionMs,
            onClose = { ui.timingBar = null },
            modifier = Modifier.align(Alignment.TopCenter),
        )
        bar == VideoPlayerTiming.Audio && audio.adjustable -> VideoPlayerTimingBar(
            timing = bar,
            delayMs = audio.delayMs,
            onSet = audioTiming::set,
            onStep = audioTiming::step,
            lineSyncPositionMs = null,
            onClose = { ui.timingBar = null },
            modifier = Modifier.align(Alignment.TopCenter),
        )
        statusShown -> Unit
        keyed != null -> {
            val delayMs = when (keyed) {
                VideoPlayerTiming.Subtitles -> subtitles.delayMs
                VideoPlayerTiming.Audio -> audio.delayMs
            }
            VideoPlayerTimingPill(
                timing = keyed,
                label = stringResource(keyed.notice, signedTimingSeconds(delayMs)),
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
        outputNotice != null -> VideoPlayerTimingPill(
            timing = VideoPlayerTiming.Audio,
            label = stringResource(
                MR.strings.anime_audio_timing_output_notice,
                signedTimingSeconds(outputNotice.delayMs),
                outputNotice.outputName,
            ),
            modifier = Modifier.align(Alignment.TopCenter),
        )
        notice != null -> VideoPlayerNoticePill(
            label = stringResource(MR.strings.anime_subtitle_timing_notice, signedTimingSeconds(notice)),
            modifier = Modifier.align(Alignment.TopCenter),
            actionLabel = stringResource(MR.strings.action_reset),
            onAction = { subtitleTiming.set(0L) },
            onDismiss = subtitleTiming::dismissNotice,
        )
    }
}

/**
 * The timing a key set a moment ago, held long enough for the pill to be read; null once it has been. The step is
 * cleared after its hold, or when the overlays leave the screen, so they don't show it again when they come back.
 */
@Composable
private fun rememberKeyedTiming(ui: VideoPlayerWatchUiState): VideoPlayerTiming? {
    val step = ui.timingKeyStep
    LaunchedEffect(step) {
        if (step == null) return@LaunchedEffect
        try {
            delay(KEYED_PILL_HOLD_MS)
        } finally {
            if (ui.timingKeyStep === step) ui.timingKeyStep = null
        }
    }
    return step?.timing
}

private const val KEYED_PILL_HOLD_MS = 1_500L
