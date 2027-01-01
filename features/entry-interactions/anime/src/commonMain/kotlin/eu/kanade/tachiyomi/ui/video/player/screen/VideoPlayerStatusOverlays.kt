package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.core.common.time.formatPlaybackTimestamp
import app.katari.enhancement.ui.preset.displayName
import app.katari.enhancement.ui.preset.nameFrom
import app.katari.entry.interactions.player.PlaybackSpeed
import app.katari.entry.interactions.source.EntryChildWebViewAction
import app.katari.entry.interactions.viewer.arrival.text
import app.katari.entry.interactions.viewer.missingsource.missingSourceFix
import eu.kanade.tachiyomi.ui.video.player.ResolveVideoStream
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerProblem
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerViewModel
import eu.kanade.tachiyomi.ui.video.player.components.SourceChoiceAction
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerEpisodeChangeError
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerLoadingOverlay
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerNoticePill
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerPicturePill
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSettingsSection
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSourcePicker
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSpeedPill
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerSwitchingOverlay
import eu.kanade.tachiyomi.ui.video.player.components.VideoSourceOptions
import eu.kanade.tachiyomi.ui.video.player.components.fixAction
import eu.kanade.tachiyomi.ui.video.player.components.problemExplanation
import eu.kanade.tachiyomi.ui.video.player.components.problemTitle
import eu.kanade.tachiyomi.ui.video.player.components.settingsSection
import eu.kanade.tachiyomi.ui.video.player.components.skippedLabel
import eu.kanade.tachiyomi.ui.video.player.components.videoPlayerEpisodeLine
import eu.kanade.tachiyomi.ui.video.player.components.videoPlayerUnderTopBarSlot
import eu.kanade.tachiyomi.ui.video.player.picture.icon
import eu.kanade.tachiyomi.ui.video.player.picture.label
import eu.kanade.tachiyomi.ui.video.player.recovery.sourceChoice
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.PictureFraming
import tachiyomi.domain.entry.model.numberLabel
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What the watch screen shows over the video about its state: loading until the first frame with the server it opens,
 * the held speed boost, a zoom, episode and source switching (an episode change can be cancelled there), a failed
 * episode change, a move to another server, a broken download, an automatic skip, a reset of the settings with its
 * Undo, a watched episode that went on from its place with Start over, an upscaling that drops frames with its lighter
 * one, the engine's notices, a playback error, a switch that failed, the subtitle timing and the first-run gesture
 * guide, which waits for a frame and steps aside for a problem screen. [heldPlaybackSpeed] is the speed playing while
 * the viewer holds it, otherwise null. [positionMs] is the playback position now.
 */
@Composable
internal fun BoxScope.VideoPlayerStatusOverlays(
    current: VideoPlayerViewModel.State.Ready,
    ui: VideoPlayerWatchUiState,
    host: VideoPlayerScreenHost,
    viewModel: VideoPlayerViewModel,
    actions: VideoPlayerWatchActions,
    engine: WatchedPlayerEngine,
    heldPlaybackSpeed: PlaybackSpeed?,
    isInPictureInPictureMode: Boolean,
    endScreenVisible: Boolean,
    seekStepSeconds: Int,
    markerSkip: VideoPlayerMarkerSkip,
    onSeek: (Long) -> Unit,
    positionMs: () -> Long,
) {
    val scope = rememberCoroutineScope()
    if (ui.startupOverlayVisible && !isInPictureInPictureMode && !ui.subtitleEditorVisible) {
        val playbackData = current.playback.playbackData
        VideoPlayerLoadingOverlay(
            videoTitle = current.entryTitle,
            episodeName = videoPlayerEpisodeLine(
                current.entryTitle,
                current.memberTitle,
                current.episodeName,
                current.childWindow.current.numberLabel,
            ),
            onOpenTitle = host.onOpenEntry,
            onBack = host.onClose,
            step = current.serverNotice?.let(VideoPlayerViewModel.LoadingStep::FallingBack)
                ?: VideoPlayerViewModel.LoadingStep.opening(current.streamSource, playbackData),
            sourceChoice = playbackData.sourceChoice()?.let { choice ->
                SourceChoiceAction(choice) { actions.openSettings(choice.settingsSection) }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }

    val episodeChange = current.episodeChange
    val failedEpisodeId = (episodeChange as? VideoPlayerViewModel.EpisodeChange.Failed)?.episodeId
    var episodePickerVisible by remember(failedEpisodeId) { mutableStateOf(false) }
    val switchingLabel = when {
        episodeChange is VideoPlayerViewModel.EpisodeChange.Loading ->
            episodeChange.arrival?.let { joinToLine(episodeChange.episodeName, it.text()) }
                ?: stringResource(MR.strings.anime_playback_loading_episode, episodeChange.episodeName)
        current.isSourceSwitching -> stringResource(MR.strings.anime_playback_switching_source)
        else -> null
    }
    val keyedSpeed = rememberKeyedSpeed(ui)
    if (!isInPictureInPictureMode && (heldPlaybackSpeed != null || keyedSpeed)) {
        VideoPlayerSpeedPill(
            speedLabel = (heldPlaybackSpeed ?: current.playback.sessionPlaybackSpeed).label,
            held = heldPlaybackSpeed != null,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
    val pictureFraming = rememberPicturePillFraming(ui)
    if (pictureFraming != null && !isInPictureInPictureMode) {
        VideoPlayerPicturePill(
            label = pictureFraming.label(),
            icon = pictureFraming.icon,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
    if (switchingLabel != null && !isInPictureInPictureMode && !ui.subtitleEditorVisible) {
        VideoPlayerSwitchingOverlay(
            label = switchingLabel,
            modifier = Modifier.align(Alignment.TopCenter),
            onCancel = viewModel::cancelEpisodeChange.takeIf {
                episodeChange is VideoPlayerViewModel.EpisodeChange.Loading
            },
        )
    }

    if (
        episodeChange is VideoPlayerViewModel.EpisodeChange.Failed &&
        !isInPictureInPictureMode &&
        !ui.subtitleEditorVisible
    ) {
        val choices = episodeChange.choices
        val sourceChoice = choices?.sourceChoice()?.let { SourceChoiceAction(it) { episodePickerVisible = true } }
        val missing = episodeChange.problem.missingSource?.let {
            missingSourceFix(it, onFixed = viewModel::retryEpisodeChange)
        }
        VideoPlayerEpisodeChangeError(
            episodeName = episodeChange.episodeName,
            title = problemTitle(episodeChange.problem, missing),
            explanation = problemExplanation(
                problem = episodeChange.problem,
                choice = sourceChoice?.choice,
                failedServers = choices?.servers.orEmpty()
                    .filter { it.key in episodeChange.failedServerKeys }
                    .map { it.label },
                missing = missing,
            ),
            fix = episodeChange.problem.fixAction(),
            missing = missing,
            sourceChoice = sourceChoice,
            onDismiss = viewModel::dismissEpisodeChange,
            onOpenWebView = episodeChange.webView?.let { webView ->
                {
                    host.onOpenWebView(
                        EntryChildWebViewAction.OPEN_IN_WEB_VIEW,
                        webView,
                        current.entryTitle,
                    )
                }
            },
            onRetry = viewModel::retryEpisodeChange,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .videoPlayerUnderTopBarSlot(),
        )
        if (choices != null) {
            VideoPlayerSourcePicker(
                visible = episodePickerVisible,
                title = current.entryTitle,
                options = VideoSourceOptions(
                    listed = choices,
                    current = choices.selection,
                    active = choices.selection,
                    preview = episodeChange.preview,
                    failedServerKeys = episodeChange.failedServerKeys,
                ),
                onPreview = viewModel::previewEpisodeChangeSelection,
                onApply = viewModel::retryEpisodeChangeWith,
                onDismissRequest = { episodePickerVisible = false },
            )
        }
    }

    // One notice shows at a time, and its time runs only once those before it are gone, so each is seen. In
    // picture-in-picture and under the subtitle editor no notice is drawn but time runs on, so an old one, such as an
    // Undo far behind, doesn't turn up afterwards.
    val noticesDrawn = !isInPictureInPictureMode && !ui.subtitleEditorVisible

    // Held until the first frame, so it doesn't cover the loading heading and its time on screen counts from then.
    val serverNotice = current.serverNotice?.takeIf { !ui.startupOverlayVisible }
    val covered = current.switchFailure != null || engine.notice != null || engine.problem != null
    if (serverNotice != null && !covered) {
        VideoPlayerNoticeTimeout(serverNotice, VideoPlayerNoticeStay.Short, viewModel::dismissServerNotice)
    }
    if (serverNotice != null && !covered && noticesDrawn) {
        VideoPlayerNoticePill(
            label = stringResource(
                MR.strings.anime_playback_server_fallback,
                serverNotice.failedServer,
                serverNotice.playingServer,
            ),
            modifier = Modifier.align(Alignment.TopCenter),
            actionLabel = stringResource(MR.strings.action_change),
            onAction = {
                viewModel.dismissServerNotice()
                actions.openSettings(VideoPlayerSettingsSection.Server)
            },
            onDismiss = viewModel::dismissServerNotice,
        )
    }

    val downloadProblem = current.downloadProblem?.takeIf { !ui.startupOverlayVisible }
    val downloadProblemCovered = covered || serverNotice != null
    if (downloadProblem != null && !downloadProblemCovered) {
        VideoPlayerNoticeTimeout(downloadProblem, VideoPlayerNoticeStay.Long, viewModel::dismissDownloadProblem)
    }
    if (downloadProblem != null && !downloadProblemCovered && noticesDrawn) {
        VideoPlayerNoticePill(
            label = stringResource(
                when (downloadProblem) {
                    ResolveVideoStream.DownloadProblem.Damaged -> MR.strings.anime_playback_download_damaged
                    ResolveVideoStream.DownloadProblem.SubtitlesMissing ->
                        MR.strings.anime_playback_download_subtitles_missing
                },
            ),
            modifier = Modifier.align(Alignment.TopCenter),
            actionLabel = stringResource(MR.strings.action_download_again),
            onAction = viewModel::downloadAgain,
            onDismiss = viewModel::dismissDownloadProblem,
            failure = true,
        )
    }

    val skipped = markerSkip.skipped
    val skippedCovered = downloadProblemCovered || downloadProblem != null
    if (skipped != null && !skippedCovered) {
        VideoPlayerNoticeTimeout(skipped, VideoPlayerNoticeStay.Short, markerSkip::dismissSkipped)
    }
    if (skipped != null && !skippedCovered && noticesDrawn) {
        VideoPlayerNoticePill(
            label = stringResource(skipped.marker.kind.skippedLabel),
            modifier = Modifier.align(Alignment.TopCenter),
            actionLabel = stringResource(MR.strings.action_undo),
            onAction = {
                markerSkip.dismissSkipped()
                onSeek(skipped.fromMs)
            },
            onDismiss = markerSkip::dismissSkipped,
        )
    }

    val resetUndo = ui.settingsResetUndo
    val resetCovered = skippedCovered || skipped != null
    if (resetUndo != null && !resetCovered) {
        VideoPlayerNoticeTimeout(resetUndo, VideoPlayerNoticeStay.Long) { ui.settingsResetUndo = null }
    }
    if (resetUndo != null && !resetCovered && noticesDrawn) {
        VideoPlayerNoticePill(
            label = stringResource(MR.strings.viewer_settings_reset_done),
            modifier = Modifier.align(Alignment.TopCenter),
            actionLabel = stringResource(MR.strings.action_undo),
            onAction = {
                ui.settingsResetUndo = null
                scope.launch { resetUndo() }
            },
            onDismiss = { ui.settingsResetUndo = null },
        )
    }

    val watchedPlaceMs = current.watchedPlaceMs?.takeUnless { ui.watchedPlaceSeen || ui.startupOverlayVisible }
    val watchedPlaceCovered = resetCovered || resetUndo != null
    if (watchedPlaceMs != null && !watchedPlaceCovered) {
        VideoPlayerNoticeTimeout(watchedPlaceMs, VideoPlayerNoticeStay.Short) { ui.watchedPlaceSeen = true }
    }
    if (watchedPlaceMs != null && !watchedPlaceCovered && noticesDrawn) {
        VideoPlayerNoticePill(
            label = stringResource(
                MR.strings.anime_playback_continued_from,
                formatPlaybackTimestamp(watchedPlaceMs),
            ),
            modifier = Modifier.align(Alignment.TopCenter),
            actionLabel = stringResource(MR.strings.action_start_over),
            onAction = {
                ui.watchedPlaceSeen = true
                onSeek(0L)
            },
            onDismiss = { ui.watchedPlaceSeen = true },
        )
    }

    val lighterUpscaling = ui.lighterUpscaling
    val lighterUpscalingCovered = watchedPlaceCovered || watchedPlaceMs != null
    if (lighterUpscaling != null && !lighterUpscalingCovered) {
        VideoPlayerNoticeTimeout(lighterUpscaling, VideoPlayerNoticeStay.Long) { ui.lighterUpscaling = null }
    }
    if (lighterUpscaling != null && !lighterUpscalingCovered && noticesDrawn) {
        val (dropping, lighter) = lighterUpscaling
        VideoPlayerNoticePill(
            label = stringResource(MR.strings.video_enhancement_drops_frames, dropping.displayName()),
            modifier = Modifier.align(Alignment.TopCenter),
            actionLabel = stringResource(MR.strings.video_enhancement_use_lighter, lighter.nameFrom(dropping)),
            onAction = {
                ui.lighterUpscaling = null
                scope.launch { current.picture.preset.setEntryOverride(lighter.id.value) }
            },
            onDismiss = { ui.lighterUpscaling = null },
        )
    }

    val shownNotice = engine.notice
    if (shownNotice != null && !isInPictureInPictureMode && !ui.subtitleEditorVisible && engine.problem == null) {
        VideoPlayerEngineNotice(
            notice = shownNotice,
            engine = engine,
            host = host,
            positionMs = { ui.playbackSnapshot.positionMs },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }

    val shownProblem = engine.problem
    if (shownProblem != null && !isInPictureInPictureMode && !ui.subtitleEditorVisible) {
        VideoPlayerEngineProblem(
            problem = shownProblem,
            current = current,
            ui = ui,
            host = host,
            viewModel = viewModel,
            actions = actions,
            engine = engine,
            modifier = Modifier.fillMaxSize(),
        )
    }

    // After the problem screen, so a retry from it that fails again says so over it.
    val switchFailure = current.switchFailure
    if (switchFailure != null) {
        VideoPlayerNoticeTimeout(switchFailure, VideoPlayerNoticeStay.Long, viewModel::dismissSwitchFailure)
    }
    if (switchFailure != null && !isInPictureInPictureMode && !ui.subtitleEditorVisible) {
        val section = (switchFailure.target?.choice ?: current.playback.playbackData.sourceChoice())?.settingsSection
        // Asking again for a pick the source doesn't offer gets the same answer.
        val notOffered = switchFailure.problem.cause == VideoPlayerProblem.Cause.NotOffered
        val fix = switchFailure.problem.fixAction()
        VideoPlayerNoticePill(
            label = switchFailure.target?.label
                ?.let {
                    val message = if (notOffered) {
                        MR.strings.anime_playback_switch_not_offered
                    } else {
                        MR.strings.anime_playback_switch_failed
                    }
                    stringResource(message, it)
                }
                ?: problemTitle(switchFailure.problem),
            modifier = Modifier.align(Alignment.TopCenter),
            actionLabel = fix?.label ?: stringResource(MR.strings.action_retry).takeUnless { notOffered },
            onAction = fix?.onClick ?: {
                viewModel.dismissSwitchFailure()
                viewModel.retrySwitch()
            },
            secondActionLabel = section?.let { stringResource(MR.strings.action_change) },
            onSecondAction = {
                viewModel.dismissSwitchFailure()
                section?.let(actions.openSettings)
            },
            onDismiss = viewModel::dismissSwitchFailure,
            failure = true,
        )
    }

    if (!isInPictureInPictureMode && !ui.subtitleEditorVisible) {
        VideoPlayerTimingOverlays(
            subtitleTiming = viewModel.subtitleTiming,
            audioTiming = host.audioTiming,
            ui = ui,
            barCovered = episodeChange is VideoPlayerViewModel.EpisodeChange.Failed || engine.problem != null,
            statusShown = switchingLabel != null ||
                episodeChange is VideoPlayerViewModel.EpisodeChange.Failed ||
                serverNotice != null ||
                downloadProblem != null ||
                skipped != null ||
                resetUndo != null ||
                watchedPlaceMs != null ||
                lighterUpscaling != null ||
                engine.notice != null ||
                engine.problem != null ||
                switchFailure != null,
            positionMs = positionMs,
        )
    }

    if (
        host.visit.gestureGuideVisible &&
        ui.frameShown &&
        !ui.startupOverlayVisible &&
        engine.problem == null &&
        !endScreenVisible &&
        !isInPictureInPictureMode &&
        !ui.subtitleEditorVisible
    ) {
        host.input.Guide(
            seekStepSeconds = seekStepSeconds,
            onDismiss = {
                host.visit.gestureGuideVisible = false
                host.preferences.gestureGuideShown.set(true)
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * The framing the picture pill shows: a gesture's preview, held a moment after it is saved so that a step the keys
 * save at once can be read too; null once that moment is over.
 */
@Composable
private fun rememberPicturePillFraming(ui: VideoPlayerWatchUiState): PictureFraming? {
    var shown by remember { mutableStateOf<PictureFraming?>(null) }
    val preview = ui.picturePreview
    LaunchedEffect(preview) {
        if (preview != null) {
            shown = preview
        } else {
            delay(PICTURE_PILL_HOLD_MS)
            shown = null
        }
    }
    return preview ?: shown
}

/** Whether a key stepped the speed a moment ago, held long enough for the pill to be read. */
@Composable
private fun rememberKeyedSpeed(ui: VideoPlayerWatchUiState): Boolean {
    var shown by remember { mutableStateOf(false) }
    val steps = ui.speedKeySteps
    LaunchedEffect(steps) {
        if (steps == 0) return@LaunchedEffect
        shown = true
        delay(KEYED_SPEED_PILL_HOLD_MS)
        shown = false
    }
    return shown
}

private const val PICTURE_PILL_HOLD_MS = 900L
private const val KEYED_SPEED_PILL_HOLD_MS = 1_500L
