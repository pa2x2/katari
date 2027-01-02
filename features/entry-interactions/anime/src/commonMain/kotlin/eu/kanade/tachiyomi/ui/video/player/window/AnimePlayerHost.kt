package eu.kanade.tachiyomi.ui.video.player.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.clipboard.TextClipboard
import app.katari.core.platform.currentPlatformContext
import app.katari.core.platform.link.LinkOpener
import app.katari.core.platform.power.ScreenIdleInhibitor
import app.katari.core.platform.share.LinkSharing
import app.katari.entry.interactions.player.AnimePlayer
import app.katari.entry.interactions.player.AnimePlayerPlacement
import app.katari.entry.interactions.player.AnimePlayerRequest
import app.katari.entry.interactions.player.AnimePlayerStage
import app.katari.entry.interactions.player.PlaybackSpeed
import app.katari.entry.interactions.settings.AnimePlayerDevicePreferences
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.entry.interactions.source.EntryChildWebViewActions
import app.katari.entry.interactions.viewer.window.ViewerBars
import app.katari.entry.interactions.viewer.window.ViewerNavigation
import app.katari.entry.interactions.viewer.window.ViewerWindow
import app.katari.entry.viewer.settings.ViewerSettingBinder
import app.katari.presentation.kit.window.LocalWindowFullScreen
import app.katari.presentation.kit.window.ReportScreenTitle
import app.katari.presentation.kit.window.WindowFullScreen
import app.katari.video.engine.spi.VideoEngine
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerViewModel
import eu.kanade.tachiyomi.ui.video.player.audio.VideoPlayerAudioTiming
import eu.kanade.tachiyomi.ui.video.player.components.videoPlayerWindowTitle
import eu.kanade.tachiyomi.ui.video.player.engine.VideoPlayerEngines
import eu.kanade.tachiyomi.ui.video.player.picture.VideoPictureEnhancement
import eu.kanade.tachiyomi.ui.video.player.playback.VideoPlayerPlaybackController
import eu.kanade.tachiyomi.ui.video.player.playback.holdExitUntilDone
import eu.kanade.tachiyomi.ui.video.player.recovery.VideoProblemAction
import eu.kanade.tachiyomi.ui.video.player.screen.VideoPlayerScreen
import eu.kanade.tachiyomi.ui.video.player.screen.VideoPlayerScreenHost
import eu.kanade.tachiyomi.ui.video.player.screen.VideoPlayerSettingBindings
import eu.kanade.tachiyomi.ui.video.player.screen.VideoPlayerVisitState
import tachiyomi.domain.entry.model.numberLabel
import tachiyomi.i18n.*

/**
 * The [AnimePlayer] of every platform. It owns what outlives each episode's composition, such as the watched player's
 * playback, and gives the screen ([VideoPlayerScreen]) what the platform does its own way ([VideoPlayerPlatform]). The
 * window it fills gets a title and full screen where it has them, and no system bars where it is the device's screen.
 */
@Inject
internal class AnimePlayerHost(
    private val platform: VideoPlayerPlatform,
    private val videoEngine: VideoEngine,
    private val preferences: AnimePlayerPreferences,
    private val devicePreferences: AnimePlayerDevicePreferences,
    private val viewerSettingBinder: ViewerSettingBinder,
    private val clipboard: TextClipboard,
    private val linkOpener: LinkOpener,
    private val linkSharing: LinkSharing,
    private val screenIdleInhibitor: ScreenIdleInhibitor,
    private val pictureEnhancement: VideoPictureEnhancement,
) : AnimePlayer {
    @Composable
    override fun Content(
        request: AnimePlayerRequest,
        navigation: ViewerNavigation,
        window: ViewerWindow?,
        stage: AnimePlayerStage?,
    ) {
        val viewModel = metroViewModel<VideoPlayerViewModel>()
        val settings = remember { VideoPlayerSettingBindings(viewerSettingBinder, preferences) }
        remember(viewModel) {
            viewModel.init(
                entryId = request.entryId,
                chapterId = request.episodeId,
                ownerEntryId = request.ownerEntryId,
                bypassMerge = request.bypassMerge,
                startPositionMs = request.startPositionMs,
                defaultPlaybackSpeed = PlaybackSpeed(
                    settings.defaultPlaybackSpeedPercent.resolveProfile().effectiveValue,
                ),
            )
        }
        val latestNavigation by rememberUpdatedState(navigation)
        val visit = rememberVisit(viewModel, settings, window, stage) { latestNavigation }
        // Before the parts, which let go of the episode's player first
        DisposableEffect(visit) {
            onDispose {
                visit.playback.release(persistState = true)
                viewModel.playbackPersistence?.let(::holdExitUntilDone)
            }
        }
        val parts = platform.rememberParts(visit)
        if (stage != null) PauseOffStage(visit.playback, stage)
        val context = currentPlatformContext()
        val fullScreen = LocalWindowFullScreen.current
        val host = remember(visit, parts, fullScreen) {
            screenHost(viewModel, visit, parts, context, fullScreen)
        }
        val inOwnPictureInPictureWindow = stage?.placement == AnimePlayerPlacement.PictureInPicture
        WindowTitle(viewModel, shown = stage == null || stage.placement == AnimePlayerPlacement.Window)
        if (window != null) WindowControls(window, viewModel)
        VideoPlayerKeepAwake(
            playback = visit.playback,
            inhibitor = screenIdleInhibitor,
            inPictureInPicture = inOwnPictureInPictureWindow,
            whilePaused = window != null,
        )
        VideoPlayerFullScreen(fullScreen, inPictureInPicture = inOwnPictureInPictureWindow) {
            VideoPlayerScreen(viewModel = viewModel, host = host)
        }
    }

    @Composable
    private fun rememberVisit(
        viewModel: VideoPlayerViewModel,
        settings: VideoPlayerSettingBindings,
        window: ViewerWindow?,
        stage: AnimePlayerStage?,
        navigation: () -> ViewerNavigation,
    ): VideoPlayerVisit {
        val scope = rememberCoroutineScope()
        return remember(viewModel, window, stage) {
            VideoPlayerVisit(
                playback = VideoPlayerPlaybackController(scope) {
                        episodeId,
                        positionMs,
                        durationMs,
                        activeMs,
                        settled,
                    ->
                    viewModel.persistPlayback(
                        episodeId = episodeId,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        activeDurationMs = activeMs,
                        settled = settled,
                    )
                },
                settings = settings,
                state = VideoPlayerVisitState(
                    gestureGuideVisible = !preferences.gestureGuideShown.get(),
                    showsRemainingTime = preferences.showsRemainingTime.get(),
                    subtitlesInPicture = preferences.subtitlesInPicture.get(),
                ),
                window = window,
                stage = stage,
                scope = scope,
                navigation = navigation,
            )
        }
    }

    private fun screenHost(
        viewModel: VideoPlayerViewModel,
        visit: VideoPlayerVisit,
        parts: VideoPlayerParts,
        context: PlatformContext,
        fullScreen: WindowFullScreen?,
    ): VideoPlayerScreenHost {
        val navigation = visit.navigation
        val webViewActions = EntryChildWebViewActions(
            linkOpener = linkOpener,
            linkSharing = linkSharing,
            openWebView = if (navigation().webViewAvailable) {
                { url, title, sourceId -> navigation().openWebView(url, title, sourceId) }
            } else {
                null
            },
        )
        return VideoPlayerScreenHost(
            engines = VideoPlayerEngines(builtIn = videoEngine, mpvAddon = parts.mpvAddon),
            preferences = preferences,
            settings = visit.settings,
            visit = visit.state,
            playback = visit.playback,
            input = parts.input,
            seekPreviewSurface = parts.seekPreviewSurface,
            pictureInPicture = parts.pictureInPicture,
            mediaControls = parts.mediaControls,
            volume = parts.volume,
            audioTiming = VideoPlayerAudioTiming(
                scope = visit.scope,
                outputs = parts.soundOutputs,
                preferences = devicePreferences,
            ),
            volumeControl = parts.volumeControl,
            fullScreen = fullScreen,
            brightness = parts.brightness,
            pictureEnhancement = pictureEnhancement,
            orientation = parts.orientation,
            clipboard = clipboard,
            webViewActions = webViewActions.offered,
            onClose = { navigation().close() },
            onOpenEntry = { navigation().openEntry(viewModel.visibleEntryId) },
            onOpenRelated = { navigation().openRelatedEntry(it) },
            onOpenDefaultSettings = {
                parts.pictureInPicture.stayOutUntilBack()
                navigation().openSettings(AnimePlayerPreferences.PROVIDER_ID)
            },
            onProblemAction = { action ->
                when (action) {
                    VideoProblemAction.OpenExtensions -> navigation().openExtensions()
                    is VideoProblemAction.OpenEntry -> navigation().openEntry(action.entryId)
                }
            },
            onOpenWebView = { action, resolution, title ->
                parts.pictureInPicture.stayOutUntilBack()
                webViewActions.perform(context, action, resolution, title)
            },
        )
    }
}

/** Pauses and saves once the player can't be seen in the app's window: covered by a screen, or with that window hidden. */
@Composable
private fun PauseOffStage(playback: VideoPlayerPlaybackController, stage: AnimePlayerStage) {
    fun pause() {
        playback.player?.pause()
        playback.flush()
    }
    val covered = stage.placement == AnimePlayerPlacement.Covered
    LaunchedEffect(playback, covered) { if (covered) pause() }
    LaunchedEffect(playback, stage) {
        stage.windowHidden.collect { hidden ->
            if (hidden && stage.placement != AnimePlayerPlacement.PictureInPicture) pause()
        }
    }
}

/** Hides the system's bars over the video, which a swipe shows for a moment, and tells [window] the episode's web page. */
@Composable
private fun WindowControls(window: ViewerWindow, viewModel: VideoPlayerViewModel) {
    DisposableEffect(window) {
        window.showBars(
            ViewerBars(statusBar = false, navigationBar = false, contentIsLight = false, overPictures = false),
        )
        onDispose {}
    }
    val state by viewModel.state.collectAsState()
    val webPage = (state as? VideoPlayerViewModel.State.Ready)?.childWebView?.url
    SideEffect { window.setWebPage(webPage) }
}

// In picture-in-picture the small window names the episode, and the main window the screens it shows
@Composable
private fun WindowTitle(viewModel: VideoPlayerViewModel, shown: Boolean) {
    val state by viewModel.state.collectAsState()
    ReportScreenTitle(
        when (val current = state) {
            is VideoPlayerViewModel.State.Ready ->
                videoPlayerWindowTitle(
                    current.entryTitle,
                    current.memberTitle,
                    current.episodeName,
                    current.childWindow.current.numberLabel,
                )
            is VideoPlayerViewModel.State.Loading ->
                current.title?.let {
                    videoPlayerWindowTitle(it, current.memberTitle, current.episodeName, current.episodeNumber)
                }
            is VideoPlayerViewModel.State.Error ->
                current.title?.let {
                    videoPlayerWindowTitle(it, current.memberTitle, current.episodeName, current.episodeNumber)
                }
        }?.takeIf { shown },
    )
}
