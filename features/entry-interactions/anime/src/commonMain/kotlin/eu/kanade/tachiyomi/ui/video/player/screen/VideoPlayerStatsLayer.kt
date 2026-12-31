package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.katari.enhancement.ui.preset.EnhancementPresetStatus
import app.katari.enhancement.ui.preset.displayName
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.ui.video.player.VideoAdaptiveQualityPreference
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerViewModel
import eu.kanade.tachiyomi.ui.video.player.engine.VideoPlayerEngine
import eu.kanade.tachiyomi.ui.video.player.engine.VideoPlayerEngineRun
import eu.kanade.tachiyomi.ui.video.player.picture.videoShownSize
import eu.kanade.tachiyomi.ui.video.player.quality.playingQuality
import eu.kanade.tachiyomi.ui.video.player.quality.qualityHeights
import eu.kanade.tachiyomi.ui.video.player.quality.shownQuality
import eu.kanade.tachiyomi.ui.video.player.stats.VideoPlayerStatsPanel
import eu.kanade.tachiyomi.ui.video.player.stats.VideoPlayerStatsSetting
import eu.kanade.tachiyomi.ui.video.player.stats.rememberVideoPlayerStatsReading
import eu.kanade.tachiyomi.ui.video.player.stats.videoPlayerStatsLines

/** The stats for nerds of what [player] plays, nothing until its first figures are read. */
@Composable
internal fun VideoPlayerStatsLayer(
    current: VideoPlayerViewModel.State.Ready,
    ui: VideoPlayerWatchUiState,
    player: VideoPlayer,
    run: VideoPlayerEngineRun,
    host: VideoPlayerScreenHost,
    controls: Boolean,
) {
    val reading = rememberVideoPlayerStatsReading(player).value ?: return
    val playback = current.playback
    val enhancement by remember(current.picture) { host.pictureEnhancement.status(current.picture) }
        .collectAsState(EnhancementPresetStatus.Off)
    val upscaling = (enhancement as? EnhancementPresetStatus.Models)
        ?.takeIf { it.ready && player.capabilities.pictureShaders }
    val setting = VideoPlayerStatsSetting(
        shown = videoShownSize(
            size = reading.videoSize,
            width = ui.pictureAreaSize.width,
            height = ui.pictureAreaSize.height,
            framing = ui.picturePreview ?: playback.pictureFraming,
        ),
        upscaling = upscaling?.preset?.displayName(),
        quality = playback.playingQuality(reading.stats.picture?.height),
        qualities = playback.qualityHeights.size,
        autoQuality = playback.shownQuality == VideoAdaptiveQualityPreference.Auto,
        namesBuiltIn = run.engine == VideoPlayerEngine.BuiltIn && host.engines.mpvAddon != null,
    )
    VideoPlayerStatsPanel(
        lines = videoPlayerStatsLines(reading, setting),
        controls = controls,
        onCopy = host.clipboard::copy,
        onClose = { host.visit.statsShown = false },
    )
}
