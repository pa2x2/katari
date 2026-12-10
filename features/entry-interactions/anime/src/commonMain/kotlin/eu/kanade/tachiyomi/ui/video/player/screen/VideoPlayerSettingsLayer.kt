package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import app.katari.entry.interactions.anime.introtimes.IntroTimesService
import app.katari.entry.interactions.settings.AnimeMarkerSkipMode
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.ui.binding.clearEntryOverrides
import app.katari.entry.viewer.settings.ui.binding.rememberViewerSettingOverrides
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.source.entry.PlaybackMarker
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerViewModel
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerEngineChoice
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerMarkerSkipRow
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSettings
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSettingsContent
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSettingsSection
import eu.kanade.tachiyomi.ui.video.player.components.videoPlayerAniSkipMatchPage
import eu.kanade.tachiyomi.ui.video.player.components.videoPlayerTheIntroDbMatchPage
import eu.kanade.tachiyomi.ui.video.player.engine.MpvAvailability
import eu.kanade.tachiyomi.ui.video.player.engine.mpvTrackPick
import eu.kanade.tachiyomi.ui.video.player.engine.pickedTrackSignal
import eu.kanade.tachiyomi.ui.video.player.introtimes.VideoPlayerIntroTimesState
import eu.kanade.tachiyomi.ui.video.player.introtimes.open
import eu.kanade.tachiyomi.ui.video.player.markers.VideoPlayerChapter
import eu.kanade.tachiyomi.ui.video.player.markers.chapterAt
import eu.kanade.tachiyomi.ui.video.player.markers.skippable
import eu.kanade.tachiyomi.ui.video.player.subtitleSelectionKey
import eu.kanade.tachiyomi.ui.video.player.timing.VideoPlayerTiming
import kotlinx.coroutines.launch

/**
 * The player settings: speed, picture, quality, subtitles, audio, source, the episode's chapters, and the title's skip
 * mode and player engine. Picking a chapter seeks to it through [onSeek] and closes the settings to show it playing.
 * Applying a source or resetting saves the progress first, and a reset leaves an Undo for the notice over the video; the subtitle settings close the settings, pause the video
 * and open the subtitle editor, while adjusting the subtitle or audio timing closes them for the timing bar over the video
 * as it plays. A track only mpv plays moves Auto to mpv when picked. When [introTimes] are looked up online, a row under the
 * skip choice says where they stand with each service and opens their page, which opens a service's match page.
 */
@Composable
internal fun VideoPlayerSettingsLayer(
    current: VideoPlayerViewModel.State.Ready,
    ui: VideoPlayerWatchUiState,
    host: VideoPlayerScreenHost,
    viewModel: VideoPlayerViewModel,
    actions: VideoPlayerWatchActions,
    currentPlayer: VideoPlayer,
    settingsSection: VideoPlayerSettingsSection?,
    isInPictureInPictureMode: Boolean,
    engine: WatchedPlayerEngine,
    markerSkipSetting: ViewerSettingBinding<AnimeMarkerSkipMode>?,
    markers: List<PlaybackMarker>,
    introTimes: VideoPlayerIntroTimesState?,
    chapters: List<VideoPlayerChapter>,
    onSeek: (Long) -> Unit,
) {
    val scope = rememberCoroutineScope()
    // An Undo after Reset saves the progress of the player playing then, which the reset may have replaced
    val latestPlayer by rememberUpdatedState(currentPlayer)
    val subtitleTiming by viewModel.subtitleTiming.state.collectAsState()
    val audioTiming by host.audioTiming.state.collectAsState()
    // The title's own values the settings mark, and Reset drops with the rest
    val overridable = remember(markerSkipSetting) { listOfNotNull(markerSkipSetting) }
    val showsMarkerSkip = markerSkipSetting != null && (introTimes != null || markers.any { it.skippable })
    VideoPlayerSettings(
        visible = ui.settingsVisible && !isInPictureInPictureMode && !ui.subtitleEditorVisible,
        onDismissRequest = actions.dismissSettings,
        overrides = rememberViewerSettingOverrides(overridable),
    ) {
        // The service whose match page shows in place of the settings, if any.
        var matchPage by remember(introTimes?.episode) { mutableStateOf<IntroTimesService?>(null) }
        val openedPage = if (introTimes?.episode == null) {
            null
        } else {
            when (val page = matchPage) {
                IntroTimesService.ANISKIP -> videoPlayerAniSkipMatchPage(
                    match = viewModel.aniSkipMatch,
                    onUse = { series ->
                        viewModel.introTimes.pickAniSkipSeries(series)
                        matchPage = null
                    },
                    onBack = { matchPage = null },
                )
                IntroTimesService.THEINTRODB, IntroTimesService.INTRODB -> videoPlayerTheIntroDbMatchPage(
                    service = page,
                    match = if (page == IntroTimesService.INTRODB) {
                        viewModel.introDbMatch
                    } else {
                        viewModel.theIntroDbMatch
                    },
                    onUse = { media ->
                        viewModel.introTimes.pickTheIntroDbMedia(media)
                        matchPage = null
                    },
                    onBack = { matchPage = null },
                )
                null -> null
            }
        }
        VideoPlayerSettingsContent(
            title = current.entryTitle,
            playback = current.playback,
            initialSection = settingsSection,
            onDismissRequest = actions.dismissSettings,
            onSelectSpeed = { speed ->
                actions.endSpeedBoost()
                viewModel.updateSessionPlaybackSpeed(speed)
            },
            onSelectPicture = viewModel::setPictureFraming,
            extraDim = host.brightness.takeIf { host.extraDimInSettings },
            onSelectAdaptiveQuality = viewModel::selectAdaptiveQuality,
            onSelectSubtitle = { selection ->
                viewModel.selectSubtitle(selection)
                pickedTrackSignal(
                    audioKey = null,
                    audio = emptyList(),
                    subtitleKey = subtitleSelectionKey(selection),
                    subtitles = current.playback.subtitleOptions,
                )?.let { engine.onTrackPicked(it, currentPlayer.currentPositionMs) }
            },
            onSelectAudioTrack = { key ->
                viewModel.selectAudioTrack(key)
                pickedTrackSignal(
                    audioKey = key,
                    audio = current.playback.audioTracks,
                    subtitleKey = null,
                    subtitles = emptyList(),
                )?.let { engine.onTrackPicked(it, currentPlayer.currentPositionMs) }
            },
            onApplySource = { selection, subtitle ->
                host.playback.persist(currentPlayer)
                // Selected first: applying the source carries the current subtitle over.
                subtitle?.let(viewModel::selectSubtitle)
                viewModel.applySourceSelection(selection)
            },
            onOpenDefaultSettings = {
                actions.dismissSettings()
                host.onOpenDefaultSettings()
            },
            onReset = {
                actions.endSpeedBoost()
                host.playback.persist(currentPlayer)
                val before = viewModel.resetPlayerSettings()
                scope.launch {
                    val restoreOverrides = clearEntryOverrides(overridable)
                    ui.settingsResetUndo = {
                        actions.endSpeedBoost()
                        host.playback.persist(latestPlayer)
                        before?.let(viewModel::restorePlayerSettings)
                        restoreOverrides()
                    }
                }
            },
            onPreviewSourceSelection = viewModel::previewSourceSelection,
            onOpenSubtitleSettings = {
                actions.endSpeedBoost()
                ui.settingsVisible = false
                ui.episodesDrawerVisible = false
                ui.subtitleEditorDraft = current.playback.subtitleAppearance
                ui.subtitleEditorKeepsInPicture = host.visit.subtitlesInPicture
                ui.resumePlaybackAfterSubtitleEditor = currentPlayer.state.value.isPlaying
                currentPlayer.pause()
                ui.subtitleEditorVisible = true
            },
            subtitleTimingDelayMs = subtitleTiming.delayMs.takeIf { subtitleTiming.adjustable },
            onAdjustSubtitleTiming = {
                actions.endSpeedBoost()
                ui.settingsVisible = false
                ui.timingBar = VideoPlayerTiming.Subtitles
            },
            audioTiming = audioTiming.takeIf { it.adjustable },
            onAdjustAudioTiming = {
                actions.endSpeedBoost()
                ui.settingsVisible = false
                ui.timingBar = VideoPlayerTiming.Audio
            },
            engine = VideoPlayerEngineChoice(
                override = current.playback.engineOverride,
                autoReason = engine.run.reason,
                mpvUsable = engine.mpv == MpvAvailability.Available,
                trackPick = mpvTrackPick(engine.run, current.playback.engineOverride, engine.mpv),
            ).takeIf { engine.mpv != MpvAvailability.Absent },
            onSelectEngine = { choice -> engine.choose(choice, currentPlayer.currentPositionMs) },
            chapters = chapters,
            currentChapter = chapters.chapterAt(ui.playbackSnapshot.positionMs),
            onSelectChapter = { chapter ->
                onSeek(chapter.startMs)
                actions.dismissSettings()
            },
            markerSkip = if (showsMarkerSkip) {
                {
                    VideoPlayerMarkerSkipRow(markerSkipSetting)
                }
            } else {
                null
            },
            introTimes = introTimes.takeIf { showsMarkerSkip },
            onChangeIntroTimes = { service ->
                introTimes ?: return@VideoPlayerSettingsContent
                when (service) {
                    IntroTimesService.ANISKIP -> viewModel.aniSkipMatch.open(introTimes, introTimes.aniSkip)
                    IntroTimesService.THEINTRODB -> viewModel.theIntroDbMatch.open(introTimes, introTimes.theIntroDb)
                    IntroTimesService.INTRODB -> viewModel.introDbMatch.open(introTimes, introTimes.introDb)
                }
                matchPage = service
            },
            onRetryIntroTimes = viewModel.introTimes::retry,
            openedPage = openedPage,
            openingEpisodeName = (current.episodeChange as? VideoPlayerViewModel.EpisodeChange.Loading)?.episodeName,
        )
    }
}
