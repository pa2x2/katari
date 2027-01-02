package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import app.katari.entry.interactions.anime.introtimes.IntroTimesService
import app.katari.entry.interactions.anime.mediamatch.MediaMatchResult
import app.katari.entry.interactions.settings.AnimeMarkerSkipMode
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.ui.binding.clearEntryOverrides
import app.katari.entry.viewer.settings.ui.binding.rememberViewerSettingOverrides
import app.katari.subtitlesearch.api.service.SubtitleServiceId
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.source.entry.PlaybackMarker
import eu.kanade.tachiyomi.source.entry.PlaybackSelection
import eu.kanade.tachiyomi.ui.video.player.VideoAdaptiveQualityPreference
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerSubtitleSelection
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerViewModel
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerEngineChoice
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerMarkerSkipRow
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerOnlineSubtitlesActions
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerPictureEnhancementRows
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSettings
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSettingsContent
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSettingsSection
import eu.kanade.tachiyomi.ui.video.player.components.videoPlayerAniSkipMatchPage
import eu.kanade.tachiyomi.ui.video.player.components.videoPlayerMediaMatchPage
import eu.kanade.tachiyomi.ui.video.player.components.videoPlayerOnlineSubtitlesPage
import eu.kanade.tachiyomi.ui.video.player.components.videoPlayerSubtitleAccountPage
import eu.kanade.tachiyomi.ui.video.player.engine.MpvAvailability
import eu.kanade.tachiyomi.ui.video.player.engine.enhancementBlock
import eu.kanade.tachiyomi.ui.video.player.engine.mpvTrackPick
import eu.kanade.tachiyomi.ui.video.player.engine.pickedTrackSignal
import eu.kanade.tachiyomi.ui.video.player.introtimes.VideoPlayerIntroTimesState
import eu.kanade.tachiyomi.ui.video.player.introtimes.label
import eu.kanade.tachiyomi.ui.video.player.introtimes.open
import eu.kanade.tachiyomi.ui.video.player.markers.VideoPlayerChapter
import eu.kanade.tachiyomi.ui.video.player.markers.chapterAt
import eu.kanade.tachiyomi.ui.video.player.markers.skippable
import eu.kanade.tachiyomi.ui.video.player.picture.videoShownSize
import eu.kanade.tachiyomi.ui.video.player.subtitleSelectionKey
import eu.kanade.tachiyomi.ui.video.player.timing.VideoPlayerTiming
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** A page of the player's settings drawn here, which shows in place of the tabs. */
private sealed interface VideoPlayerOpenedPage {
    data class IntroTimesMatch(val service: IntroTimesService) : VideoPlayerOpenedPage
    data object OnlineSubtitles : VideoPlayerOpenedPage

    /** The series match page opened from the online subtitle search. */
    data object SubtitleMatch : VideoPlayerOpenedPage
    data class SubtitleAccount(val service: SubtitleServiceId) : VideoPlayerOpenedPage
}

/**
 * The player settings: speed, picture, the series' upscaling, quality, subtitles, audio, source, the episode's chapters,
 * and the title's skip mode and player engine. Picking a chapter seeks to it through [onSeek] and closes the settings to show it playing.
 * Changing the source saves the progress first, and a reset leaves an Undo for the notice over the video; the subtitle
 * settings close the settings, pause the video and open the subtitle editor, while adjusting the subtitle or audio
 * timing closes them for the timing bar over the video as it plays. A track only mpv plays moves Auto to mpv when picked. When [introTimes] are looked up online, a row under the
 * skip choice says where they stand with each service and opens their page, which opens a service's match page. While
 * finding subtitles online is on, the subtitles offer the online search, whose page opens the series match and the
 * services' sign-in.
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
    onArrangeTools: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val subtitleTiming by viewModel.subtitleTiming.state.collectAsState()
    val audioTiming by host.audioTiming.state.collectAsState()
    // The title's own values the settings mark, and Reset drops with the rest
    val overridable = remember(markerSkipSetting, current.picture) {
        listOfNotNull(markerSkipSetting) + current.picture.all
    }
    val videoSize by remember(currentPlayer) {
        currentPlayer.state.map { it.videoSize }.distinctUntilChanged()
    }.collectAsState(null)
    val showsMarkerSkip = markerSkipSetting != null && (introTimes != null || markers.any { it.skippable })
    VideoPlayerSettings(
        visible = ui.settingsVisible && !isInPictureInPictureMode && !ui.subtitleEditorVisible,
        onDismissRequest = actions.dismissSettings,
        overrides = rememberViewerSettingOverrides(overridable),
    ) {
        // The page that shows in place of the settings, if any.
        var playerPage by remember(current.chapterId) { mutableStateOf<VideoPlayerOpenedPage?>(null) }
        val onlineServices by viewModel.onlineSubtitles.services.collectAsState(emptyList())
        val adjustSubtitleTiming = {
            actions.endSpeedBoost()
            ui.settingsVisible = false
            ui.timingBar = VideoPlayerTiming.Subtitles
        }
        val openedPage = when (val page = playerPage) {
            is VideoPlayerOpenedPage.IntroTimesMatch -> introTimes?.episode?.let { episode ->
                when (page.service) {
                    IntroTimesService.ANISKIP -> videoPlayerAniSkipMatchPage(
                        match = viewModel.aniSkipMatch,
                        onUse = { series ->
                            viewModel.introTimes.pickAniSkipSeries(series)
                            playerPage = null
                        },
                        onBack = { playerPage = null },
                    )
                    IntroTimesService.THEINTRODB, IntroTimesService.INTRODB -> videoPlayerMediaMatchPage(
                        title = stringResource(
                            MR.strings.anime_intro_times_match_title,
                            stringResource(page.service.label),
                        ),
                        match = if (page.service == IntroTimesService.INTRODB) {
                            viewModel.introDbMatch
                        } else {
                            viewModel.theIntroDbMatch
                        },
                        onUse = { media ->
                            viewModel.pickMediaMatch(episode.scope, media)
                            playerPage = null
                        },
                        onBack = { playerPage = null },
                    )
                }
            }
            VideoPlayerOpenedPage.OnlineSubtitles -> viewModel.onlineSubtitles.state.collectAsState().value
                ?.takeIf { it.chapterId == current.chapterId }
                ?.let { state ->
                    videoPlayerOnlineSubtitlesPage(
                        state = state,
                        services = onlineServices,
                        offeredLanguages = viewModel.onlineSubtitles.offeredLanguages,
                        actions = VideoPlayerOnlineSubtitlesActions(
                            playingKey = (current.playback.currentSubtitle as? VideoPlayerSubtitleSelection.External)
                                ?.subtitle?.key,
                            onPick = viewModel.onlineSubtitles::pick,
                            onRemove = viewModel.onlineSubtitles::remove,
                            onToggleLanguage = viewModel.onlineSubtitles::toggleLanguage,
                            onSetLanguages = viewModel.onlineSubtitles::setLanguages,
                            onRetry = viewModel.onlineSubtitles::retry,
                            onAdjustTiming = adjustSubtitleTiming,
                            onChangeMatch = {
                                state.episode?.let { episode ->
                                    val match = state.matched?.match
                                    viewModel.subtitleMatch.open(
                                        episode = episode,
                                        lengthMs = 0L,
                                        current = (match as? MediaMatchResult.Found)?.media,
                                        pickedNone = match == MediaMatchResult.TurnedOff,
                                    )
                                    playerPage = VideoPlayerOpenedPage.SubtitleMatch
                                }
                            },
                            onAccount = { service -> playerPage = VideoPlayerOpenedPage.SubtitleAccount(service.id) },
                        ),
                        onBack = { playerPage = null },
                    )
                }
            VideoPlayerOpenedPage.SubtitleMatch -> viewModel.onlineSubtitles.state.collectAsState().value?.episode
                ?.let { episode ->
                    videoPlayerMediaMatchPage(
                        title = stringResource(MR.strings.subtitle_search_match_title),
                        match = viewModel.subtitleMatch,
                        onUse = { media ->
                            viewModel.pickMediaMatch(episode.scope, media)
                            playerPage = VideoPlayerOpenedPage.OnlineSubtitles
                        },
                        onBack = { playerPage = VideoPlayerOpenedPage.OnlineSubtitles },
                    )
                }
            is VideoPlayerOpenedPage.SubtitleAccount -> onlineServices.firstOrNull { it.id == page.service }
                ?.let { service -> service.account?.let { service to it } }
                ?.let { (service, account) ->
                    videoPlayerSubtitleAccountPage(
                        service = service,
                        account = account,
                        onBack = { playerPage = VideoPlayerOpenedPage.OnlineSubtitles },
                    )
                }
            null -> null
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
            // Shift with the wheel or the arrows sets it too, which nothing on the screen shows; a swipe is found
            extraDim = host.brightness.takeIf { host.input.hovers },
            qualitySetting = host.preferences.preferredQualityHeight,
            subtitleLookSetting = host.preferences.defaultSubtitlePosition,
            pictureEnhancement = {
                VideoPlayerPictureEnhancementRows(
                    enhancement = host.pictureEnhancement,
                    settings = current.picture,
                    blocked = enhancementBlock(
                        pictureShaders = currentPlayer.capabilities.pictureShaders,
                        run = engine.run,
                        override = current.playback.engineOverride,
                        mpv = engine.mpv,
                    ),
                    shown = videoShownSize(
                        size = videoSize,
                        width = ui.pictureAreaSize.width,
                        height = ui.pictureAreaSize.height,
                        framing = current.playback.pictureFraming,
                    ),
                )
            },
            onSelectQuality = { quality ->
                host.playback.persist(currentPlayer)
                viewModel.selectQuality(quality)
            },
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
            onUseAutomaticSource = {
                host.playback.persist(currentPlayer)
                viewModel.applySourceSelection(PlaybackSelection(), VideoAdaptiveQualityPreference.Auto)
            },
            onOpenDefaultSettings = {
                actions.dismissSettings()
                host.onOpenDefaultSettings()
            },
            onArrangeTools = {
                actions.dismissSettings()
                onArrangeTools()
            },
            onReset = {
                actions.endSpeedBoost()
                scope.launch {
                    val before = viewModel.resetPlayerSettings()
                    val restoreOverrides = clearEntryOverrides(overridable)
                    ui.settingsResetUndo = {
                        actions.endSpeedBoost()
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
            onAdjustSubtitleTiming = adjustSubtitleTiming,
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
                playerPage = VideoPlayerOpenedPage.IntroTimesMatch(service)
            },
            onRetryIntroTimes = viewModel.introTimes::retry,
            onFindOnline = if (onlineServices.isEmpty()) {
                null
            } else {
                {
                    viewModel.onlineSubtitles.open(current.chapterId)
                    playerPage = VideoPlayerOpenedPage.OnlineSubtitles
                }
            },
            openedPage = openedPage,
            openingEpisodeName = (current.episodeChange as? VideoPlayerViewModel.EpisodeChange.Loading)?.episodeName,
        )
    }
}
