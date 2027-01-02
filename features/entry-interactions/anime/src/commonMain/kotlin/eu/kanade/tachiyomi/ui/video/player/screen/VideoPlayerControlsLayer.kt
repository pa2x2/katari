package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.player.tools.PlayerTool
import app.katari.entry.interactions.source.EntryChildWebViewAction
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.interactions.source.rememberChildUnlocking
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolsState
import app.katari.presentation.kit.focus.ViewerBarsFocus
import app.katari.presentation.kit.shortcut.LocalKeyboardShortcuts
import app.katari.presentation.kit.window.currentWindowLayout
import eu.kanade.tachiyomi.source.entry.PlaybackMarker
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerViewModel
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerOverlay
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSeekDismissal
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSettingsSection
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerVolumeButton
import eu.kanade.tachiyomi.ui.video.player.components.videoPlayerEpisodeLine
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerSeekDirection
import eu.kanade.tachiyomi.ui.video.player.markers.VideoPlayerChapter
import eu.kanade.tachiyomi.ui.video.player.markers.VideoPlayerSkipCountdown
import eu.kanade.tachiyomi.ui.video.player.markers.VideoPlayerSkipOffer
import eu.kanade.tachiyomi.ui.video.player.markers.partNameAt
import eu.kanade.tachiyomi.ui.video.player.markers.skippable
import eu.kanade.tachiyomi.ui.video.player.picture.toggled
import eu.kanade.tachiyomi.ui.video.player.rotatedVideoPlayerOrientation
import eu.kanade.tachiyomi.ui.video.player.tools.videoPlayerToolItems
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.numberLabel

/**
 * The player controls over the video: top bar, transport, timeline with scrubbing, seek preview, [markers] and the
 * chapter or marked part playing, the skip button, the episode drawer and the lock. Hidden in picture-in-picture, in the subtitle
 * editor and until the first frame.
 */
@Composable
internal fun VideoPlayerControlsLayer(
    current: VideoPlayerViewModel.State.Ready,
    ui: VideoPlayerWatchUiState,
    seekPreview: VideoPlayerSeekPreviewSession,
    scrub: VideoPlayerScrub,
    host: VideoPlayerScreenHost,
    viewModel: VideoPlayerViewModel,
    actions: VideoPlayerWatchActions,
    isInPictureInPictureMode: Boolean,
    endScreenVisible: Boolean,
    displayedPositionMs: Long,
    hidePlayerChrome: Boolean,
    seekStepSeconds: Int,
    markers: List<PlaybackMarker>,
    chapters: List<VideoPlayerChapter>,
    skipOffer: VideoPlayerSkipOffer?,
    skipShown: Boolean,
    skipStandsOut: Boolean,
    skipCountdown: VideoPlayerSkipCountdown?,
    onSkip: () -> Unit,
    tools: ViewerToolsState<PlayerTool>,
    bars: ViewerBarsFocus,
    /** The stats for nerds, told whether the controls show with them; they show while [statsShown]. */
    stats: @Composable (controls: Boolean) -> Unit,
    statsShown: Boolean,
) {
    val windowLayout = currentWindowLayout()
    // The chapters cover every marker; without them the markers alone cut the timeline.
    val markerBoundariesMs = remember(chapters, markers) {
        if (chapters.isNotEmpty()) {
            chapters.drop(1).map { it.startMs }
        } else {
            markers.flatMap { listOf(it.startMs, it.endMs) }.distinct()
        }
    }
    val markedParts = remember(markers) { markers.filter { it.skippable } }
    val partAt = remember(chapters, markers) { { positionMs: Long -> partNameAt(chapters, markers, positionMs) } }
    val hovers = host.input.hovers || ui.mousePointer
    // Once nothing hovers, the controls stop reporting where a mouse is, so a mouse they last saw on one of them, or on
    // the timeline, must not keep them shown or the time it pointed at
    LaunchedEffect(hovers) {
        if (!hovers) {
            ui.pointerOverControls = false
            ui.timelinePointerMs = null
        }
    }
    val shown = !isInPictureInPictureMode && !ui.subtitleEditorVisible && !ui.startupOverlayVisible
    val openLockedEpisode = rememberChildUnlocking(
        unlocking = viewModel.childUnlocking,
        openWebView = { page: EntryChildWebViewResolution.Available ->
            host.onOpenWebView(EntryChildWebViewAction.OPEN_IN_WEB_VIEW, page, current.entryTitle)
        }.takeIf { EntryChildWebViewAction.OPEN_IN_WEB_VIEW in host.webViewActions },
    )
    VideoPlayerTimelineHoverEffect(ui)
    val toggleLock = {
        actions.endSpeedBoost()
        host.visit.controlsLocked = !host.visit.controlsLocked
        ui.controlsVisible = true
        ui.settingsVisible = false
        ui.episodesDrawerVisible = false
        ui.isScrubbing = false
        ui.registerControllerInteraction(true)
        // Against stray touches, which neither a mouse nor a remote makes
    }.takeIf { !host.input.hovers && !host.input.byRemote }
    val singleTitle by viewModel.singleTitle.title.collectAsState()
    val toolItems = videoPlayerToolItems(
        singleTitle = singleTitle,
        onToggleLibrary = viewModel.singleTitle::toggleLibrary,
        onLock = toggleLock,
        onEnterPictureInPicture = host.pictureInPicture::enterFromControls.takeIf { host.pictureInPicture.showsButton },
        onOpenSettings = { actions.openSettings(null) },
        playbackSpeedLabel = current.playback.sessionPlaybackSpeed.label,
        onOpenSpeed = { actions.openSettings(VideoPlayerSettingsSection.Speed) },
        subtitlesAvailable = current.playback.hasSubtitleSelection,
        onOpenSubtitles = { actions.openSettings(VideoPlayerSettingsSection.Subtitles) },
        onRotate = {
            host.visit.orientationOverride =
                rotatedVideoPlayerOrientation(windowLayout.size.width > windowLayout.size.height)
            ui.registerControllerInteraction(true)
        }.takeIf { host.orientation != null && windowLayout.honoursOrientationRequests },
        picture = current.playback.pictureFraming,
        onTogglePicture = {
            viewModel.setPictureFraming(current.playback.pictureFraming.toggled())
            ui.registerControllerInteraction(true)
        },
        listsEpisodes = current.listsEpisodes,
        onOpenEpisodes = actions.openEpisodes,
        fullScreen = host.fullScreen?.isFullScreen,
        onToggleFullScreen = actions.toggleFullScreen,
        childWebView = current.childWebView,
        webViewActions = host.webViewActions,
        onChildWebViewAction = { action, resolution ->
            host.onOpenWebView(action, resolution, current.entryTitle)
        },
        statsShown = host.visit.statsShown,
        onToggleStats = {
            host.visit.statsShown = !host.visit.statsShown
            ui.registerControllerInteraction(true)
        },
    )
    VideoPlayerSeekDismissal(ui.seekFeedbackState) {
        ui.ignoreNextGestureSeekTapUp = false
        ui.seekFeedbackState = null
    }
    if (shown) {
        VideoPlayerOverlay(
            visible = ui.controlsVisible,
            endScreenVisible = endScreenVisible,
            locked = host.visit.controlsLocked,
            videoTitle = current.entryTitle,
            episodeName = videoPlayerEpisodeLine(
                current.entryTitle,
                current.memberTitle,
                current.episodeName,
                current.childWindow.current.numberLabel,
            ),
            onOpenTitle = host.onOpenEntry,
            playbackSnapshot = ui.playbackSnapshot,
            displayedPositionMs = displayedPositionMs,
            isScrubbing = ui.isScrubbing,
            episodesDrawerVisible = ui.episodesDrawerVisible,
            currentEpisodeId = current.chapterId,
            episodeListItems = current.chapterListItems,
            expandedMemberIds = viewModel.expandedMemberIds.collectAsState().value,
            expandedGroupIds = viewModel.expandedGroupIds.collectAsState().value,
            playbackStateByEpisodeId = current.playbackStateByChapterId,
            sourceAvailable = current.sourceAvailable,
            hasPreviousEpisode = current.previousChapterId != null,
            hasNextEpisode = current.nextChapterId != null,
            openingEpisodeId = (current.episodeChange as? VideoPlayerViewModel.EpisodeChange.Loading)?.episodeId,
            seekStepSeconds = seekStepSeconds,
            seekFeedbackState = ui.seekFeedbackState,
            seekPreviewState = seekPreview.state,
            seekPreviewPicture = seekPreview.player?.let { player ->
                { modifier -> host.seekPreviewSurface.Picture(player, modifier) }
            },
            seekPreviewAspectRatio = seekPreview.aspectRatio,
            sideGestureFeedbackState = ui.sideGestureFeedbackState,
            hideChromeForSeekFeedback = hidePlayerChrome,
            onSideGestureFeedbackDismissed = {
                ui.sideGestureFeedbackState = null
            },
            onBack = host.onClose,
            onUnlock = toggleLock,
            tools = tools,
            bars = bars,
            toolItems = toolItems,
            volume = host.volumeControl?.let { control ->
                { VideoPlayerVolumeButton(control, host.playback.player) { ui.registerControllerInteraction(true) } }
            },
            onDismissEpisodes = actions.dismissEpisodes,
            onMemberToggled = viewModel::toggleMemberExpanded,
            onGroupToggled = viewModel::toggleGroupExpanded,
            onOpenLockedEpisode = openLockedEpisode,
            onEpisodeSelected = { episode: EntryChapter ->
                if (episode.id != current.chapterId) {
                    actions.endSpeedBoost()
                    ui.episodesDrawerVisible = false
                    ui.controlsVisible = !host.visit.controlsLocked
                    actions.leaveEpisodeEnd()
                    host.playback.flush()
                    viewModel.playEpisode(
                        visibleEntryId = current.visibleEntryId,
                        ownerEntryId = episode.entryId,
                        episodeId = episode.id,
                    )
                }
            },
            onPreviousEpisode = actions.previousEpisode,
            onSeekBackward = { actions.seekFromControls(VideoPlayerSeekDirection.Backward) },
            onTogglePlayback = { actions.togglePlayback(true) },
            onSeekForward = { actions.seekFromControls(VideoPlayerSeekDirection.Forward) },
            onNextEpisode = actions.nextEpisode,
            onScrubStarted = scrub::start,
            onScrubPositionChange = scrub::moveTo,
            onScrubFinished = scrub::finish,
            onScrubStep = actions.scrubStep,
            showsRemainingTime = host.visit.showsRemainingTime,
            onToggleRemainingTime = {
                host.visit.showsRemainingTime = !host.visit.showsRemainingTime
                host.preferences.showsRemainingTime.set(host.visit.showsRemainingTime)
                ui.registerControllerInteraction(true)
            },
            markerBoundariesMs = markerBoundariesMs,
            markedParts = markedParts,
            partAt = partAt,
            onOpenChapters = {
                actions.openSettings(VideoPlayerSettingsSection.Chapters)
            }.takeIf { chapters.isNotEmpty() },
            skipOffer = skipOffer,
            skipShown = skipShown,
            // Where keys work the player, Enter presses it until Tab moves on. A remote's OK also plays and pauses, so
            // it has it only while the button stands out.
            skipTakesFocus = LocalKeyboardShortcuts.current != null || (host.input.byRemote && skipStandsOut),
            skipCountdown = skipCountdown,
            onSkip = onSkip,
            onPointerOverControlsChange = { over: Boolean ->
                ui.pointerOverControls = over
            }.takeIf { hovers },
            onBarReachChange = { reach -> ui.barReach = reach },
            onBottomControlsChange = { controls -> ui.bottomControls = controls },
            onTimelineHover = { positionMs: Long? -> ui.timelinePointerMs = positionMs }.takeIf { hovers },
            timelineHoverMs = ui.timelineHoverMs,
            stats = stats,
            statsShown = statsShown,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
