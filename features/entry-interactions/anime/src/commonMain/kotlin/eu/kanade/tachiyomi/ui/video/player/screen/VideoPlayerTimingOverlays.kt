package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    if (notice != null) {
        LaunchedEffect(notice) {
            delay(NOTICE_MS)
            subtitleTiming.dismissNotice()
        }
    }
    val outputNotice = audioTiming.outputNotice.collectAsState().value
    if (outputNotice != null) {
        LaunchedEffect(outputNotice) {
            delay(OUTPUT_NOTICE_MS)
            audioTiming.dismissOutputNotice()
        }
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

/** The timing a key set a moment ago, held long enough for the pill to be read; null once it has been. */
@Composable
private fun rememberKeyedTiming(ui: VideoPlayerWatchUiState): VideoPlayerTiming? {
    var shown by remember { mutableStateOf<VideoPlayerTiming?>(null) }
    val step = ui.timingKeyStep
    LaunchedEffect(step) {
        if (step == null) return@LaunchedEffect
        shown = step.timing
        delay(KEYED_PILL_HOLD_MS)
        shown = null
    }
    return shown
}

private const val NOTICE_MS = 8_000L

// Long enough to read an output's name, shorter than a notice with an action to reach
private const val OUTPUT_NOTICE_MS = 4_000L
private const val KEYED_PILL_HOLD_MS = 1_500L
