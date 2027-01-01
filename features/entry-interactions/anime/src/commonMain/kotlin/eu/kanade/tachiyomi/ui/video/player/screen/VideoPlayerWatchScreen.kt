package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.core.common.time.formatPlaybackTimestamp
import app.katari.entry.interactions.anime.introtimes.IntroTimesService
import app.katari.entry.interactions.anime.state.lastPartMs
import app.katari.entry.interactions.player.tools.PlayerTool
import app.katari.entry.interactions.source.EntryChildWebViewAction
import app.katari.entry.viewer.chrome.ui.handoff.ProgressOfferNote
import app.katari.entry.viewer.chrome.ui.tools.rememberViewerToolsState
import app.katari.presentation.kit.feedback.ScreenMessagesOverlay
import app.katari.presentation.kit.focus.ViewerBarsTabStop
import app.katari.presentation.kit.focus.rememberViewerBarsFocus
import app.katari.presentation.kit.focus.usesScreenReader
import app.katari.presentation.kit.focus.viewerBars
import app.katari.presentation.kit.shortcut.KeyboardShortcutScope
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.background
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.video.engine.spi.player.VideoPlayerState
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerContentOverlay
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerViewModel
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerEndScreen
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerEpisodeChangeError
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerErrorOverlay
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerLoadingOverlay
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerOverlay
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSettings
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSettingsContent
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSettingsSection
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSingleTitleEndScreen
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSwitchingOverlay
import eu.kanade.tachiyomi.ui.video.player.components.VideoSubtitleEditorOverlay
import eu.kanade.tachiyomi.ui.video.player.components.videoPlayerSafeContentPadding
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerSeekDirection
import eu.kanade.tachiyomi.ui.video.player.gesture.resolveVideoPlayerSeekPosition
import eu.kanade.tachiyomi.ui.video.player.introtimes.Effect
import eu.kanade.tachiyomi.ui.video.player.introtimes.introTimesServices
import eu.kanade.tachiyomi.ui.video.player.introtimes.onlineMarkers
import eu.kanade.tachiyomi.ui.video.player.markers.VideoPlayerSkipOffer
import eu.kanade.tachiyomi.ui.video.player.mediacontrols.VideoMetadata
import eu.kanade.tachiyomi.ui.video.player.pip.VideoPlayerPictureInPictureScene
import eu.kanade.tachiyomi.ui.video.player.playback.VideoPlayerPlaybackSnapshot
import eu.kanade.tachiyomi.ui.video.player.playback.capturePlaybackSnapshot
import eu.kanade.tachiyomi.ui.video.player.playback.coerceToPlaybackDuration
import eu.kanade.tachiyomi.ui.video.player.posture.VideoPlayerPosture
import eu.kanade.tachiyomi.ui.video.player.posture.currentVideoPlayerPosture
import eu.kanade.tachiyomi.ui.video.player.rotatedVideoPlayerOrientation
import eu.kanade.tachiyomi.ui.video.player.subtitle.VideoSubtitleAppearance
import eu.kanade.tachiyomi.ui.video.player.tracks.applyAdaptiveQuality
import eu.kanade.tachiyomi.ui.video.player.tracks.applyAudioTrack
import eu.kanade.tachiyomi.ui.video.player.tracks.applySubtitleSelection
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.PictureFraming
import tachiyomi.domain.entry.model.asEntryCover
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToLong

/**
 * The screen while an episode plays: the video and its input, the controls, the end screen, the settings and the
 * subtitle editor, and the overlays for loading, switching and errors. It attaches each new episode's player to the
 * host's playback, picture-in-picture and media controls.
 */
@Composable
internal fun VideoPlayerWatchScreen(
    current: VideoPlayerViewModel.State.Ready,
    viewModel: VideoPlayerViewModel,
    host: VideoPlayerScreenHost,
) {
    val visit = host.visit
    val playback = host.playback
    val pictureInPicture = host.pictureInPicture
    val brightness = host.brightness
    val volume = host.volume
    val mediaControls = host.mediaControls
    val resolvedSeekPreview by host.settings.seekPreview.state.collectAsState()
    val seekPreviewEnabled = resolvedSeekPreview.effectiveValue
    val resolvedSeekStep by host.settings.seekStep.state.collectAsState()
    val seekStepSeconds = resolvedSeekStep.effectiveValue
    val resolvedAutoPlayNext by host.settings.autoPlayNext.state.collectAsState()
    val autoPlayNext = resolvedAutoPlayNext.effectiveValue

    val ui = remember(current.chapterId, current.streamUrl) {
        VideoPlayerWatchUiState(
            subtitleAppearance = current.playback.subtitleAppearance,
            resumePositionMs = current.resumePositionMs,
        )
    }
    var settingsSection by remember { mutableStateOf<VideoPlayerSettingsSection?>(null) }
    val engine = rememberWatchedPlayerEngine(current, host, viewModel)
    engine.NoticeEffects()
    val nextEpisode = rememberVideoPlayerNextEpisodeState(current.chapterId)
    val temporarySpeedBoost = remember { mutableStateOf(false) }
    var temporarySpeedBoostActive by temporarySpeedBoost
    val isInPictureInPictureMode = pictureInPicture.isInPictureInPictureMode
    // A picture-in-picture window of the player's own draws the picture, subtitles and end screen this hands it
    val inOwnWindow = isInPictureInPictureMode && pictureInPicture.drawsOwnWindow
    val posture = currentVideoPlayerPosture()
    // Half-open on a table the controls have their own half, so nothing that keeps the picture clear hides them
    val controlsPinned = posture is VideoPlayerPosture.Tabletop
    LaunchedEffect(ui, controlsPinned) {
        if (controlsPinned) ui.controlsVisible = true
    }
    val shouldHideChromeForSeekFeedback = ui.seekFeedbackState?.hidePlayerChrome == true
    // The problem screen covers the controls, which the keyboard would still go to
    val problemShown = engine.problem != null
    val hidePlayerChrome =
        (shouldHideChromeForSeekFeedback && !controlsPinned) || isInPictureInPictureMode || problemShown
    val nextEpisodeAvailable = current.nextChapterId != null
    val episodeOpening = current.episodeChange is VideoPlayerViewModel.EpisodeChange.Loading
    val singleTitle by viewModel.singleTitle.title.collectAsState()
    val hasEndScreen = when {
        nextEpisodeAvailable -> !isInPictureInPictureMode || pictureInPicture.drawsOwnWindow
        // A picture-in-picture window has no room for what a finished title offers
        else -> singleTitle != null && !isInPictureInPictureMode
    }
    val endScreenVisible = ui.playbackSnapshot.playbackEnded &&
        hasEndScreen &&
        !nextEpisode.endScreenDismissed &&
        !episodeOpening &&
        !ui.subtitleEditorVisible
    val heldPlaybackSpeed = current.playback.sessionPlaybackSpeed.held.takeIf { temporarySpeedBoostActive }
    val effectivePlaybackSpeed = heldPlaybackSpeed ?: current.playback.sessionPlaybackSpeed
    val onPreviousEpisode = {
        if (current.canPlayPrevious) {
            temporarySpeedBoostActive = false
            ui.controlsVisible = !visit.controlsLocked
            ui.settingsVisible = false
            ui.episodesDrawerVisible = false
            ui.subtitleEditorVisible = false
            ui.isScrubbing = false
            nextEpisode.leaveEpisodeEnd(ui.playbackSnapshot.playbackEnded)
            ui.controllerInteractionSequence += 1L
            playback.flush()
            viewModel.playPreviousEpisode()
        }
    }
    val leaveForNextEpisode = { atCredits: Boolean ->
        if (current.canPlayNext) {
            val finished = atCredits || with(ui.playbackSnapshot) {
                durationMs > 0L && positionMs >= lastPartMs(durationMs)
            }
            temporarySpeedBoostActive = false
            nextEpisode.leaveEpisodeEnd(ui.playbackSnapshot.playbackEnded)
            ui.controlsVisible = !visit.controlsLocked
            ui.settingsVisible = false
            ui.episodesDrawerVisible = false
            ui.subtitleEditorVisible = false
            ui.isScrubbing = false
            ui.controllerInteractionSequence += 1L
            if (finished) playback.finish() else playback.flush()
            viewModel.playNextEpisode()
        }
    }
    val onNextEpisode = { leaveForNextEpisode(false) }
    SideEffect {
        mediaControls.onNextEpisode = onNextEpisode
        mediaControls.onPreviousEpisode = onPreviousEpisode
        mediaControls.setEpisodeNavigation(
            canPlayPrevious = current.canPlayPrevious,
            canPlayNext = current.canPlayNext,
        )
        pictureInPicture.setEpisodeNavigation(
            onPreviousEpisode = onPreviousEpisode.takeIf { current.canPlayPrevious },
            onNextEpisode = onNextEpisode.takeIf { current.canPlayNext },
        )
    }
    val latestPlayback = rememberUpdatedState(current.playback)
    val publishSnapshot: (VideoPlayerPlaybackSnapshot) -> Unit = { snapshot ->
        ui.playbackSnapshot = snapshot
        pictureInPicture.onPlaybackSnapshot(snapshot)
    }
    val currentPlayer = rememberWatchedPlayer(
        current = current,
        seekStepSeconds = seekStepSeconds,
        host = host,
        viewModel = viewModel,
        ui = ui,
        latestPlayback = latestPlayback,
        publishSnapshot = publishSnapshot,
        engine = engine,
    )

    val registerControllerInteraction: (Boolean) -> Unit = ui::registerControllerInteraction
    val openSettings: (VideoPlayerSettingsSection?) -> Unit = { section ->
        temporarySpeedBoostActive = false
        ui.episodesDrawerVisible = false
        settingsSection = section
        ui.settingsVisible = true
        registerControllerInteraction(true)
    }
    val seekInDirection: (VideoPlayerSeekDirection, Boolean) -> Unit = { direction, hidePlayerChrome ->
        val durationMs = ui.playbackSnapshot.durationMs.takeIf { it > 0L }
            ?: currentPlayer.state.value.durationMs?.coerceAtLeast(0L)
            ?: 0L
        val basePositionMs = if (ui.isScrubbing) ui.scrubPositionMs else currentPlayer.currentPositionMs
        val targetPositionMs = resolveVideoPlayerSeekPosition(
            positionMs = basePositionMs,
            durationMs = durationMs,
            direction = direction,
            stepSeconds = seekStepSeconds,
        )

        ui.isScrubbing = false
        ui.scrubPositionMs = targetPositionMs
        ui.playbackSnapshot = ui.playbackSnapshot.copy(positionMs = targetPositionMs)
        currentPlayer.seekTo(targetPositionMs)
        ui.triggerSeekFeedback(direction, abs(targetPositionMs - basePositionMs), hidePlayerChrome)
    }
    val performGestureSeek: (VideoPlayerSeekDirection) -> Unit = { direction ->
        if (!controlsPinned) ui.controlsVisible = false
        registerControllerInteraction(false)
        seekInDirection(direction, true)
    }
    val togglePlayback: (Boolean) -> Unit = { showControls ->
        registerControllerInteraction(showControls)
        // Before the seek, which has a player that ended mean to play again
        val pauses = currentPlayer.state.value.meansToPlay
        if (ui.playbackSnapshot.playbackEnded) {
            currentPlayer.seekTo(0L)
        }
        if (pauses) {
            currentPlayer.pause()
        } else {
            currentPlayer.play()
        }
    }

    val markerSkipSetting = rememberMarkerSkipSetting(host, current.visibleEntryId)
    val markerSkipMode = markerSkipSetting?.let { it.state.collectAsState().value.effectiveValue }
    val markerSkip = rememberVideoPlayerMarkerSkip(current.chapterId)
    val findsIntroTimesOnline = host.settings.findIntroTimesOnline.state.collectAsState().value.effectiveValue
    val fromAniSkip = host.settings.introTimesFromAniSkip.state.collectAsState().value.effectiveValue
    val fromTheIntroDb = host.settings.introTimesFromTheIntroDb.state.collectAsState().value.effectiveValue
    val fromIntroDb = host.settings.introTimesFromIntroDb.state.collectAsState().value.effectiveValue
    val introTimesServices = remember(
        findsIntroTimesOnline,
        fromAniSkip,
        fromTheIntroDb,
        fromIntroDb,
        current.stream.markers,
    ) {
        introTimesServices(
            settingOn = findsIntroTimesOnline,
            turnedOn = buildSet {
                if (fromAniSkip) add(IntroTimesService.ANISKIP)
                if (fromTheIntroDb) add(IntroTimesService.THEINTRODB)
                if (fromIntroDb) add(IntroTimesService.INTRODB)
            },
            streamMarkers = current.stream.markers,
        )
    }
    val introTimes by viewModel.introTimes.state.collectAsState()
    val onlineMarkers = remember(current.chapterId, introTimesServices, introTimes) {
        onlineMarkers(current.chapterId, introTimesServices, introTimes)
    }
    val markers = remember(current.stream.markers, onlineMarkers) {
        current.stream.markers + onlineMarkers.map { it.marker }
    }
    // Moving on to the next episode waits while another opens, so its offer at the credits steps aside meanwhile.
    val skipOffer = markerSkip.offerAt(
        mode = markerSkipMode,
        positionMs = ui.playbackSnapshot.positionMs,
        durationMs = ui.playbackSnapshot.durationMs,
        markers = markers,
        hasNextEpisode = nextEpisodeAvailable,
    )?.takeUnless { it.goesToNextEpisode && episodeOpening }
    val chapters = rememberVideoPlayerChapters(currentPlayer, markers, ui.playbackSnapshot.durationMs)
    val seekToPosition: (Long) -> Unit = { positionMs ->
        ui.scrubPositionMs = positionMs
        ui.playbackSnapshot = ui.playbackSnapshot.copy(positionMs = positionMs)
        currentPlayer.seekTo(positionMs)
    }
    val skipCountdown = markerSkip.countdownFor(markerSkipMode, skipOffer)
    // A marker's first seconds, or its countdown, show the button by itself; after that it comes and goes with the
    // controls, Unlock included, as the lock guards against stray touches, not against skipping.
    val skipStandsOut = skipOffer?.prominent == true || skipCountdown != null
    val skipShown = skipOffer != null &&
        !ui.startupOverlayVisible &&
        !endScreenVisible &&
        !hidePlayerChrome &&
        (skipStandsOut || ui.controlsVisible)
    val takeSkip = { offer: VideoPlayerSkipOffer, leavesEpisode: Boolean ->
        if (leavesEpisode) leaveForNextEpisode(true) else seekToPosition(offer.targetMs)
    }
    // With auto-play off nothing but a press opens the next episode, so an automatic skip stops at the end screen
    val autoSkipLeavesEpisode = autoPlayNext && skipOffer?.goesToNextEpisode == true
    markerSkip.Effects(
        mode = markerSkipMode,
        offer = skipOffer,
        leavesEpisode = autoSkipLeavesEpisode,
        placeMs = current.watchedPlaceMs,
        ui = ui,
        onSkip = { offer -> takeSkip(offer, autoSkipLeavesEpisode) },
    )
    val skip: () -> Unit = { skipOffer?.let { takeSkip(it, it.goesToNextEpisode) } }

    DisposableEffect(brightness) {
        brightness.show()
        onDispose { brightness.hide() }
    }

    LaunchedEffect(current.chapterId, current.streamUrl, current.playbackRevision) {
        engine.problem = null
        ui.startupOverlayVisible = true
        ui.settingsVisible = false
        ui.episodesDrawerVisible = false
        ui.subtitleEditorVisible = false
        ui.subtitleEditorDraft = current.playback.subtitleAppearance
        ui.resumePlaybackAfterSubtitleEditor = false
        temporarySpeedBoostActive = false
        nextEpisode.countdownElapsedMs = 0L
        nextEpisode.endScreenDismissed = false
        ui.controlsVisible = !isInPictureInPictureMode && !visit.controlsLocked
        ui.isScrubbing = false
        ui.ignoreNextGestureSeekTapUp = false
        ui.seekFeedbackState = null
        ui.sideGestureFeedbackState = null
        volume.sync(currentPlayer)
        ui.scrubPositionMs = current.resumePositionMs.coerceAtLeast(0L)
        ui.playbackSnapshot = VideoPlayerPlaybackSnapshot(positionMs = ui.scrubPositionMs)
        ui.controllerInteractionSequence += 1L
        playback.attach(currentPlayer)
        mediaControls.attach(
            player = currentPlayer,
            metadata = VideoMetadata(
                title = current.episodeName ?: current.entryTitle,
                series = current.entryTitle.takeIf { current.episodeName != null },
                episodePreviewUrl = current.childWindow.current.previewUrl,
                cover = current.entry.asEntryCover(),
            ),
            seekStepSeconds = seekStepSeconds,
        )
        currentPlayer.applyAdaptiveQuality(current.playback.currentAdaptiveQuality)
        currentPlayer.applySubtitleSelection(current.playback.currentSubtitle)
        currentPlayer.setPlayWhenReady(true)
        currentPlayer.prepare()
        publishSnapshot(currentPlayer.capturePlaybackSnapshot())
    }

    // After the effect above, which starts every new player playing.
    LaunchedEffect(currentPlayer) {
        snapshotFlow { visit.pendingPausedStartMs }.filterNotNull().collectLatest { positionMs ->
            visit.pendingPausedStartMs = null
            currentPlayer.setPlayWhenReady(false)
            currentPlayer.seekTo(positionMs)
            // A paused player is ready once it shows the frame. The controls wait for that, as their coming up is how
            // the showcase knows its still is ready: Play alone shows from the pause on, loaded or not. It is then at the
            // frame's own time, which is up to a frame away from the one asked for.
            currentPlayer.state.first {
                abs(it.positionMs - positionMs) <= LONGEST_FRAME_MS && it.playback == VideoPlayerState.Playback.Ready
            }
            if (!visit.controlsLocked) {
                ui.controlsVisible = true
                ui.controlsHeldAtInteraction = ui.controllerInteractionSequence
            }
        }
    }

    LaunchedEffect(currentPlayer, current.picture) {
        host.pictureEnhancement.run(current.picture, currentPlayer)
    }
    LaunchedEffect(currentPlayer, current.picture) {
        host.pictureEnhancement.offerLighter(current.picture, currentPlayer) { ui.lighterUpscaling = it }
    }
    // Enhancement picked while the built-in player plays moves Auto to mpv, as Auto chosen for a series with it does
    LaunchedEffect(currentPlayer, current.picture, current.playback.engineOverride) {
        current.picture.observeEnhances().filter {
            it
        }.collect { engine.onEnhancement(currentPlayer.currentPositionMs) }
    }

    viewModel.introTimes.Effect(current.chapterId, introTimesServices) { ui.playbackSnapshot.durationMs }

    LaunchedEffect(current.playback.currentAdaptiveQuality, currentPlayer) {
        currentPlayer.applyAdaptiveQuality(current.playback.currentAdaptiveQuality)
    }

    LaunchedEffect(current.playback.currentSubtitle, currentPlayer) {
        currentPlayer.applySubtitleSelection(current.playback.currentSubtitle)
    }

    val subtitleTiming by viewModel.subtitleTiming.state.collectAsState()
    val subtitleDelayMs = subtitleTiming.delayFor(current.chapterId)
    LaunchedEffect(subtitleDelayMs, currentPlayer) {
        currentPlayer.setSubtitleDelay(subtitleDelayMs)
    }

    val audioDelayMs = host.audioTiming.state.collectAsState().value.delayMs
    // An audio timing makes up for how late a sound output plays, which doesn't change with the speed, while the
    // engines delay the sound by the video's own time.
    LaunchedEffect(audioDelayMs, effectivePlaybackSpeed, currentPlayer) {
        currentPlayer.setAudioDelay((audioDelayMs * effectivePlaybackSpeed.multiplier).roundToLong())
    }

    LaunchedEffect(current.playback.currentAudioTrackKey, currentPlayer) {
        currentPlayer.applyAudioTrack(current.playback.currentAudioTrackKey, current.stream.audioTracks)
    }

    LaunchedEffect(effectivePlaybackSpeed, currentPlayer) {
        currentPlayer.setSpeed(effectivePlaybackSpeed.multiplier)
    }

    // A subtitle added to the playing episode or removed, here or on another device, reaches the player as it plays on.
    val subtitles = current.stream.subtitles
    val playerSubtitles = remember(currentPlayer) { mutableStateOf(subtitles) }
    LaunchedEffect(currentPlayer, subtitles) {
        if (subtitles == playerSubtitles.value) return@LaunchedEffect
        playerSubtitles.value = subtitles
        currentPlayer.setSubtitles(subtitles)
    }

    val seekPreview = rememberVideoPlayerSeekPreviewSession(
        current = current,
        enabled = seekPreviewEnabled,
        host = host,
    )
    val scrub = rememberVideoPlayerScrub(ui, seekPreview, pictureInPicture, currentPlayer)

    // The video stands still for what it offers instead of itself
    val answerAwaited = endScreenVisible ||
        problemShown ||
        current.episodeChange is VideoPlayerViewModel.EpisodeChange.Failed

    // Ahead of what opens over the picture, such as the settings, so Escape closes that first
    val bars = rememberViewerBarsFocus(
        visible = ui.controlsVisible && !problemShown,
        tabLabel = stringResource(MR.strings.anime_shortcut_go_through_controls),
        onShow = { registerControllerInteraction(true) },
        onHide = { if (!controlsPinned) ui.controlsVisible = false },
    )
    val tools = rememberViewerToolsState(PlayerTool.catalogue, host.preferences.toolLayout)
    VideoPlayerControlsAutoHide(
        ui = ui,
        controlsPinned = controlsPinned ||
            (bars.held && (answerAwaited || !host.input.byRemote)) ||
            tools.arranging ||
            tools.menuOpen ||
            usesScreenReader(),
        delayMs = if (host.input.byRemote) REMOTE_CONTROLS_AUTO_HIDE_DELAY_MS else CONTROLS_AUTO_HIDE_DELAY_MS,
    )
    LaunchedEffect(answerAwaited) {
        if (answerAwaited && host.input.byRemote) bars.goToOffer()
    }

    val displayedPositionMs = if (ui.isScrubbing) {
        ui.scrubPositionMs.coerceToPlaybackDuration(ui.playbackSnapshot.durationMs)
    } else {
        ui.playbackSnapshot.positionMs
    }
    seekPreview.FrameRequestsEffect(
        ui = ui,
        visit = visit,
        isInPictureInPictureMode = isInPictureInPictureMode,
        isSourceSwitching = current.isSourceSwitching,
    )
    LaunchedEffect(ui, current.playback.pictureFraming) {
        ui.picturePreview = null
    }
    val dismissEpisodes = {
        ui.episodesDrawerVisible = false
        registerControllerInteraction(true)
    }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = ui.episodesDrawerVisible,
        onBackCompleted = dismissEpisodes,
    )
    val dismissSettings = {
        temporarySpeedBoostActive = false
        ui.settingsVisible = false
        registerControllerInteraction(true)
    }
    // The landscape side panel is drawn in the player's window; the portrait sheet handles back itself.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = ui.settingsVisible,
        onBackCompleted = dismissSettings,
    )
    val actions = VideoPlayerWatchActions(
        previousEpisode = onPreviousEpisode,
        nextEpisode = onNextEpisode,
        openSettings = openSettings,
        dismissSettings = dismissSettings,
        togglePlayback = togglePlayback,
        seekFromControls = { direction ->
            registerControllerInteraction(true)
            seekInDirection(direction, false)
        },
        gestureSeek = performGestureSeek,
        seekStep = { direction ->
            registerControllerInteraction(false)
            seekInDirection(direction, false)
        },
        scrubStep = { direction, held -> scrub.step(direction, seekStepSeconds, held) },
        finishScrub = scrub::finish,
        toggleFullScreen = {
            host.fullScreen?.toggle()
            registerControllerInteraction(false)
        },
        openEpisodes = {
            if (current.listsEpisodes) {
                temporarySpeedBoostActive = false
                ui.settingsVisible = false
                ui.episodesDrawerVisible = true
                registerControllerInteraction(true)
            }
        },
        dismissEpisodes = dismissEpisodes,
        skip = skip,
        endSpeedBoost = { temporarySpeedBoostActive = false },
        leaveEpisodeEnd = { nextEpisode.leaveEpisodeEnd(ui.playbackSnapshot.playbackEnded) },
    )
    val inputTarget = rememberVideoPlayerWatchInputTarget(
        ui = ui,
        host = host,
        viewModel = viewModel,
        speedBoost = temporarySpeedBoost,
        current = current,
        player = currentPlayer,
        actions = actions,
        controlsPinned = controlsPinned,
        seekGestureModeActive = shouldHideChromeForSeekFeedback,
        skipOffered = skipOffer != null,
        skipStandsOut = skipShown && skipStandsOut,
        seekStepSeconds = seekStepSeconds,
        bars = bars,
        covered = answerAwaited || tools.arranging || isInPictureInPictureMode,
    )
    LaunchedEffect(isInPictureInPictureMode) {
        if (isInPictureInPictureMode) {
            temporarySpeedBoostActive = false
            ui.controlsVisible = false
            ui.settingsVisible = false
            ui.episodesDrawerVisible = false
            ui.subtitleEditorVisible = false
            ui.isScrubbing = false
            ui.ignoreNextGestureSeekTapUp = false
            ui.seekFeedbackState = null
            ui.sideGestureFeedbackState = null
        } else {
            host.onHideSystemUi()
        }
    }
    LaunchedEffect(current.episodeChange is VideoPlayerViewModel.EpisodeChange.Failed) {
        if (current.episodeChange is VideoPlayerViewModel.EpisodeChange.Failed) {
            // The episode stays; it waits for Retry instead of running on under the error.
            currentPlayer.pause()
        }
    }
    nextEpisode.Effects(
        ui = ui,
        current = current,
        viewModel = viewModel,
        autoPlayNext = autoPlayNext,
        endScreenVisible = endScreenVisible,
        playsNextAtEnd = isInPictureInPictureMode && !pictureInPicture.drawsOwnWindow,
        onNextEpisode = onNextEpisode,
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceContainer.Media)
            .videoPlayerPointerKind(ui, bars)
            .viewerBars(bars),
    ) {
        // Half-open on a table the picture, and the gestures on it, keep to the upper half
        val pictureArea = when (posture) {
            is VideoPlayerPosture.Tabletop -> Modifier.fillMaxWidth().height(posture.pictureBottom)
            else -> Modifier.fillMaxSize()
        }
        if (!inOwnWindow) {
            host.input.Picture(
                player = currentPlayer,
                target = inputTarget,
                modifier = pictureArea.background(SurfaceContainer.Media).onSizeChanged { ui.pictureAreaSize = it },
            )

            VideoPlayerSubtitles(
                player = currentPlayer,
                current = current,
                ui = ui,
                aspectRatio = inputTarget.videoAspectRatio,
                framing = inputTarget.pictureFraming,
                keepSubtitlesInPicture = visit.subtitlesInPicture,
                bottomControls = { ui.bottomControls },
                modifier = pictureArea,
            )
        }

        VideoPlayerContentOverlay(
            dim = brightness.pictureDim,
            color = null,
            colorBlendMode = null,
            modifier = pictureArea,
        )

        if (inOwnWindow) {
            pictureInPicture.Window(
                VideoPlayerPictureInPictureScene(
                    player = currentPlayer,
                    input = inputTarget,
                    snapshot = ui.playbackSnapshot,
                    title = inputTarget.title,
                    starting = ui.startupOverlayVisible,
                    endScreenVisible = endScreenVisible,
                    subtitles = { modifier ->
                        VideoPlayerSubtitles(
                            player = currentPlayer,
                            current = current,
                            ui = ui,
                            aspectRatio = inputTarget.videoAspectRatio,
                            framing = PictureFraming.Fit,
                            keepSubtitlesInPicture = visit.subtitlesInPicture,
                            bottomControls = { emptyList() },
                            modifier = modifier,
                        )
                    },
                    pictureDim = brightness.pictureDim,
                    endScreen = { modifier ->
                        nextEpisode.EndScreen(
                            visible = endScreenVisible,
                            nextEpisodeName = current.childWindow.next?.name.orEmpty(),
                            autoPlayNext = autoPlayNext,
                            onPlayNext = onNextEpisode,
                            modifier = modifier,
                            compact = true,
                        )
                    },
                ),
            )
        } else {
            // The Undo of credits skipped by themselves has Enter first, while it shows over the end screen they led to
            KeyboardShortcutScope(active = markerSkip.skipped == null) {
                if (singleTitle != null) {
                    VideoPlayerSingleTitleEndScreen(
                        visible = endScreenVisible,
                        single = viewModel.singleTitle,
                        onWatchAgain = { togglePlayback(false) },
                        onDismiss = { nextEpisode.endScreenDismissed = true },
                        // On a table the bar is on the other half
                        topBarReach = ui.barReach?.top?.takeUnless { controlsPinned } ?: 0,
                        modifier = pictureArea,
                    )
                } else {
                    nextEpisode.EndScreen(
                        visible = endScreenVisible,
                        nextEpisodeName = current.childWindow.next?.name.orEmpty(),
                        autoPlayNext = autoPlayNext,
                        onPlayNext = onNextEpisode,
                    )
                }
            }
        }

        VideoPlayerControlsLayer(
            current = current,
            ui = ui,
            seekPreview = seekPreview,
            scrub = scrub,
            host = host,
            viewModel = viewModel,
            actions = actions,
            isInPictureInPictureMode = isInPictureInPictureMode,
            endScreenVisible = endScreenVisible,
            displayedPositionMs = displayedPositionMs,
            hidePlayerChrome = hidePlayerChrome,
            seekStepSeconds = seekStepSeconds,
            markers = markers,
            chapters = chapters,
            skipOffer = skipOffer,
            skipShown = skipShown,
            skipStandsOut = skipStandsOut,
            skipCountdown = skipCountdown,
            onSkip = skip,
            tools = tools,
            bars = bars,
            stats = { controls ->
                VideoPlayerStatsLayer(
                    current = current,
                    ui = ui,
                    player = currentPlayer,
                    run = engine.run,
                    host = host,
                    controls = controls,
                )
            },
            // The end screen and a problem's take the picture's place
            statsShown = visit.statsShown && !endScreenVisible && !problemShown,
        )

        // A notice that comes up just as the viewer goes to skip doesn't take Enter from the button. A failed episode
        // change does, as the episode is paused for it.
        val skipKeepsEnter = skipShown &&
            !inputTarget.panelOpen &&
            current.episodeChange !is VideoPlayerViewModel.EpisodeChange.Failed
        KeyboardShortcutScope(active = !skipKeepsEnter) {
            VideoPlayerStatusOverlays(
                current = current,
                ui = ui,
                host = host,
                viewModel = viewModel,
                actions = actions,
                engine = engine,
                heldPlaybackSpeed = heldPlaybackSpeed,
                isInPictureInPictureMode = isInPictureInPictureMode,
                endScreenVisible = endScreenVisible,
                seekStepSeconds = seekStepSeconds,
                markerSkip = markerSkip,
                onSeek = seekToPosition,
                positionMs = { currentPlayer.currentPositionMs },
            )

            val progressOffer by viewModel.progressOffers.offer.collectAsState()
            progressOffer?.takeIf { !isInPictureInPictureMode && !inOwnWindow }?.let { offer ->
                ProgressOfferNote(
                    deviceName = offer.deviceName,
                    place = formatPlaybackTimestamp(offer.positionMs).let { time ->
                        if (current.listsEpisodes) {
                            stringResource(MR.strings.list_pair, offer.episodeName, time)
                        } else {
                            time
                        }
                    },
                    onGoThere = { viewModel.goToProgressOffer()?.let(seekToPosition) },
                    onDismiss = viewModel.progressOffers::dismiss,
                    // At the top, clear of the controls and subtitles at the bottom
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .safeDrawingPadding()
                        .padding(KatariTheme.spacing.l),
                )
            }
        }

        if (!isInPictureInPictureMode) {
            val controlsReach = ui.barReach?.bottom?.takeIf { ui.controlsVisible && !answerAwaited } ?: 0
            ScreenMessagesOverlay(
                modifier = Modifier.padding(bottom = with(LocalDensity.current) { controlsReach.toDp() }),
            )
        }

        // After the messages, so Tab goes to theirs first
        ViewerBarsTabStop(
            bars,
            enabled = !isInPictureInPictureMode &&
                !ui.subtitleEditorVisible &&
                !ui.startupOverlayVisible &&
                !problemShown,
        )

        VideoPlayerSettingsLayer(
            current = current,
            ui = ui,
            host = host,
            viewModel = viewModel,
            actions = actions,
            currentPlayer = currentPlayer,
            settingsSection = settingsSection,
            isInPictureInPictureMode = isInPictureInPictureMode,
            engine = engine,
            markerSkipSetting = markerSkipSetting,
            markers = markers,
            introTimes = introTimes?.takeIf { introTimesServices.isNotEmpty() && it.chapterId == current.chapterId },
            chapters = chapters,
            onSeek = seekToPosition,
            onArrangeTools = tools::startArranging,
        )

        VideoPlayerSubtitleEditorLayer(
            current = current,
            ui = ui,
            host = host,
            viewModel = viewModel,
            actions = actions,
            currentPlayer = currentPlayer,
            isInPictureInPictureMode = isInPictureInPictureMode,
        )
    }
}

/** How long one frame may last: a film shows 24 a second, some video 20. */
private const val LONGEST_FRAME_MS = 50L
