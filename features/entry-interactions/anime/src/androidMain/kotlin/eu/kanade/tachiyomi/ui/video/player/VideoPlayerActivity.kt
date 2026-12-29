package eu.kanade.tachiyomi.ui.video.player

import android.app.Activity
import android.app.assist.AssistContent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import app.katari.core.metro.metroGraph
import app.katari.entry.interactions.anime.R
import app.katari.entry.interactions.media.session.ViewerScreenNames
import app.katari.entry.interactions.player.PlaybackSpeed
import app.katari.entry.interactions.runtime.EntryInteractionActivityGraph
import app.katari.entry.interactions.runtime.keepEntryInteractionAwake
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.entry.interactions.source.EntryChildWebViewAction
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.interactions.source.entryChildWebViewActions
import app.katari.entry.interactions.source.openEntry
import app.katari.entry.interactions.source.openExtensions
import app.katari.entry.interactions.source.openRelatedEntry
import app.katari.entry.viewer.settings.navigation.openViewerSettings
import app.katari.telemetry.NamedScreen
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import eu.kanade.tachiyomi.ui.video.player.audio.VideoPlayerAudioTiming
import eu.kanade.tachiyomi.ui.video.player.audio.deviceSoundOutputs
import eu.kanade.tachiyomi.ui.video.player.background.VideoPlayerBackgroundPlayback
import eu.kanade.tachiyomi.ui.video.player.brightness.WindowBrightness
import eu.kanade.tachiyomi.ui.video.player.engine.InstalledMpvAddonEngine
import eu.kanade.tachiyomi.ui.video.player.engine.VideoPlayerEngines
import eu.kanade.tachiyomi.ui.video.player.gesture.RemoteVideoPlayerInput
import eu.kanade.tachiyomi.ui.video.player.gesture.TouchVideoPlayerInput
import eu.kanade.tachiyomi.ui.video.player.pip.ActivityPictureInPicture
import eu.kanade.tachiyomi.ui.video.player.playback.VideoPlayerPlaybackController
import eu.kanade.tachiyomi.ui.video.player.recovery.VideoProblemAction
import eu.kanade.tachiyomi.ui.video.player.screen.VideoPlayerScreen
import eu.kanade.tachiyomi.ui.video.player.screen.VideoPlayerScreenHost
import eu.kanade.tachiyomi.ui.video.player.screen.VideoPlayerSettingBindings
import eu.kanade.tachiyomi.ui.video.player.screen.VideoPlayerVisitState
import eu.kanade.tachiyomi.ui.video.player.surface.TextureSeekPreviewSurface
import eu.kanade.tachiyomi.ui.video.player.volume.DeviceStreamVolume
import eu.kanade.tachiyomi.util.system.DeviceUtil
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.flow.flowOf
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource

/**
 * The anime player on Android. It holds the window setup, the lifecycle and the owners that outlive each episode's
 * composition: the watched player's playback, picture-in-picture, background playback, brightness and volume. The
 * screen itself is the shared [VideoPlayerScreen], which gets Android's engines, touch input, picture-in-picture, media
 * controls, brightness, volume and orientation from it.
 */
class VideoPlayerActivity : AppCompatActivity(), NamedScreen {
    override val shownScreenName get() = ViewerScreenNames.ANIME_PLAYER

    private val viewModel by viewModels<VideoPlayerViewModel> { metroGraph<ViewModelGraph>().metroViewModelFactory }
    private val dependencies by lazy { metroGraph<AnimePlayerGraph>().animePlayerDependencies }
    private val settings by lazy {
        VideoPlayerSettingBindings(dependencies.viewerSettingBinder, dependencies.animePlayerPreferences)
    }
    private val windowInsetsController by lazy { WindowInsetsControllerCompat(window, window.decorView) }
    private val visit by lazy {
        VideoPlayerVisitState(
            gestureGuideVisible = !dependencies.animePlayerPreferences.gestureGuideShown.get(),
            showsRemainingTime = dependencies.animePlayerPreferences.showsRemainingTime.get(),
            subtitlesInPicture = dependencies.animePlayerPreferences.subtitlesInPicture.get(),
        )
    }
    private val playback by lazy {
        VideoPlayerPlaybackController(lifecycleScope) { episodeId, positionMs, durationMs, activeDurationMs, settled ->
            viewModel.persistPlayback(
                episodeId = episodeId,
                positionMs = positionMs,
                durationMs = durationMs,
                activeDurationMs = activeDurationMs,
                settled = settled,
            )
        }
    }
    private val isTv by lazy { DeviceUtil.isTv(this) }
    private val remote by lazy { if (isTv) RemoteVideoPlayerInput() else null }
    private val pictureInPicture by lazy { ActivityPictureInPicture(this) { playback.player } }
    private val background by lazy { VideoPlayerBackgroundPlayback(this) }
    private val brightness by lazy {
        WindowBrightness(window, contentResolver, dependencies.devicePreferences)
    }
    private val episodeWebViewActions by lazy { entryChildWebViewActions() }
    private val volume by lazy { DeviceStreamVolume(getSystemService(Context.AUDIO_SERVICE) as AudioManager) }

    override fun onCreate(savedInstanceState: Bundle?) {
        val activityGraph = metroGraph<EntryInteractionActivityGraph>()
        registerAnimePlayerSecureScreen(activityGraph.readerBasePreferences, activityGraph.securityPreferences)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_OPEN,
                R.anim.shared_axis_x_push_enter,
                R.anim.shared_axis_x_push_exit,
            )
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.shared_axis_x_push_enter, R.anim.shared_axis_x_push_exit)
        }

        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        hideSystemUi()
        keepEntryInteractionAwake(
            inhibitor = activityGraph.screenIdleInhibitor,
            reason = stringResource(MR.strings.anime_playback_keeps_screen_awake),
            wanted = flowOf(true),
        )

        super.onCreate(savedInstanceState)

        pictureInPicture.onCreate(autoEnter = settings.autoEnterPictureInPicture.resolveProfile().effectiveValue)
        background.setEnabled(settings.backgroundPlayback.resolveProfile().effectiveValue)
        brightness.restore()
        volume.sync(playback.player)
        brightness.registerObserver()

        val animeId = intent.extras?.getLong(EXTRA_VIDEO_ID, INVALID_ID) ?: INVALID_ID
        val ownerAnimeId = intent.extras?.getLong(EXTRA_OWNER_VIDEO_ID, animeId) ?: animeId
        val episodeId = intent.extras?.getLong(EXTRA_EPISODE_ID, INVALID_ID) ?: INVALID_ID
        val bypassMerge = intent.extras?.getBoolean(EXTRA_BYPASS_MERGE, false) ?: false
        val startPositionMs = intent.extras
            ?.takeIf { it.containsKey(EXTRA_START_POSITION_MS) }
            ?.getLong(EXTRA_START_POSITION_MS)
        if (animeId == INVALID_ID || episodeId == INVALID_ID) {
            finish()
            return
        }
        viewModel.init(
            entryId = animeId,
            chapterId = episodeId,
            ownerEntryId = ownerAnimeId,
            bypassMerge = bypassMerge,
            startPositionMs = startPositionMs,
            defaultPlaybackSpeed = PlaybackSpeed(settings.defaultPlaybackSpeedPercent.resolveProfile().effectiveValue),
        )

        val host = VideoPlayerScreenHost(
            engines = VideoPlayerEngines(
                builtIn = dependencies.videoEngine,
                mpvAddon = InstalledMpvAddonEngine(
                    engine = dependencies.mpvEngine,
                    addon = dependencies.mpvAddon,
                    installation = dependencies.mpvAddonInstallation,
                    networkConnectivity = dependencies.networkConnectivity,
                    onOpenSettings = {
                        openViewerSettings(
                            AnimePlayerPreferences.PROVIDER_ID,
                            highlight = stringResource(MR.strings.mpv_addon),
                        )
                    },
                ),
            ),
            preferences = dependencies.animePlayerPreferences,
            settings = settings,
            visit = visit,
            playback = playback,
            input = remote ?: TouchVideoPlayerInput,
            seekPreviewSurface = TextureSeekPreviewSurface,
            pictureInPicture = pictureInPicture,
            mediaControls = background,
            volume = volume,
            audioTiming = VideoPlayerAudioTiming(
                scope = lifecycleScope,
                outputs = deviceSoundOutputs(this, getSystemService(Context.AUDIO_SERVICE) as AudioManager),
                preferences = dependencies.devicePreferences,
            ),
            volumeControl = null,
            fullScreen = null,
            brightness = brightness,
            pictureEnhancement = dependencies.pictureEnhancement,
            extraDimInSettings = false,
            orientation = if (isTv) null else ActivityOrientationRequests(this),
            locksControls = !isTv,
            clipboard = dependencies.textClipboard,
            webViewActions = episodeWebViewActions.offered,
            onClose = ::finish,
            onOpenEntry = { openEntry(viewModel.visibleEntryId) },
            onOpenRelated = ::openRelatedEntry,
            onHideSystemUi = ::hideSystemUi,
            onOpenDefaultSettings = { openViewerSettings(AnimePlayerPreferences.PROVIDER_ID) },
            onProblemAction = { action ->
                when (action) {
                    VideoProblemAction.OpenExtensions -> openExtensions()
                    is VideoProblemAction.OpenEntry -> openEntry(action.entryId)
                }
            },
            onOpenWebView = ::launchEpisodeWebViewAction,
        )
        setPlayerComposeContent {
            VideoPlayerScreen(
                viewModel = viewModel,
                host = host,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pausedStartPositionMs(intent)?.let { visit.pendingPausedStartMs = it }
        // The one player is asked to open every episode, also while it plays another one in picture-in-picture. An
        // intent without an episode, such as the media notification's, only brings it forward.
        val opensAnother = intent.hasExtra(EXTRA_EPISODE_ID) &&
            (
                intent.getLongExtra(EXTRA_EPISODE_ID, INVALID_ID) != viewModel.chapterId ||
                    intent.hasExtra(EXTRA_START_POSITION_MS)
                )
        if (opensAnother) {
            finish()
            startActivity(Intent(intent))
        }
    }

    override fun finish() {
        super.finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_CLOSE,
                R.anim.shared_axis_x_pop_enter,
                R.anim.shared_axis_x_pop_exit,
            )
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.shared_axis_x_pop_enter, R.anim.shared_axis_x_pop_exit)
        }
    }

    override fun onResume() {
        super.onResume()
        background.setEnabled(settings.backgroundPlayback.resolveProfile().effectiveValue)
        pictureInPicture.onResume(autoEnter = settings.autoEnterPictureInPicture.resolveProfile().effectiveValue)
        brightness.sync()
        volume.sync(playback.player)
        hideSystemUi()
    }

    override fun onPause() {
        playback.flush()
        super.onPause()
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        // Compose would take the arrows to find something to focus before the player could
        val handled = remote?.onKey(event) == true || super.dispatchKeyEvent(event)
        if (
            event.action == android.view.KeyEvent.ACTION_UP &&
            (
                event.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN ||
                    event.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP ||
                    event.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_MUTE
                )
        ) {
            volume.sync(playback.player)
        }
        return handled
    }

    override fun onUserLeaveHint() {
        pictureInPicture.onUserLeaveHint()
        super.onUserLeaveHint()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pictureInPicture.onModeChanged(isInPictureInPictureMode)
        if (!isInPictureInPictureMode) {
            // Closing the picture-in-picture window stops the activity while it is still in picture-in-picture, so
            // onStop let the video play on. The mode ends afterwards, with the activity already stopped.
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                pauseUnlessPlayingInBackground()
                playback.flush()
            }
            hideSystemUi()
        }
    }

    override fun onProvideAssistContent(outContent: AssistContent) {
        super.onProvideAssistContent(outContent)
        val resolution = (viewModel.state.value as? VideoPlayerViewModel.State.Ready)?.childWebView
        resolution?.url?.let { outContent.webUri = android.net.Uri.parse(it) }
    }

    override fun onStop() {
        brightness.remember()
        pauseUnlessPlayingInBackground()
        playback.flush()
        super.onStop()
    }

    override fun onDestroy() {
        brightness.unregisterObserver()
        pictureInPicture.release()
        background.release()
        playback.release(persistState = false)
        super.onDestroy()
    }

    private fun pauseUnlessPlayingInBackground() {
        if (pictureInPicture.pausesOnStop && !background.enabled) {
            playback.player?.pause()
        }
    }

    private fun hideSystemUi() {
        windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun launchEpisodeWebViewAction(
        action: EntryChildWebViewAction,
        resolution: EntryChildWebViewResolution.Available,
        title: String,
    ) {
        pictureInPicture.suppressForNavigation()
        runCatching { episodeWebViewActions.perform(this, action, resolution, title) }
            .onFailure {
                pictureInPicture.onNavigationFailed()
                toast(it.message)
            }
    }

    companion object {
        private const val EXTRA_VIDEO_ID = "video_id"
        private const val EXTRA_OWNER_VIDEO_ID = "owner_video_id"
        private const val EXTRA_EPISODE_ID = "episode_id"
        private const val EXTRA_BYPASS_MERGE = "bypass_merge"
        private const val EXTRA_START_POSITION_MS = "start_position_ms"
        private const val INVALID_ID = -1L

        fun newIntent(
            context: Context,
            entry: tachiyomi.domain.entry.model.Entry,
            chapter: tachiyomi.domain.entry.model.EntryChapter,
            ownerEntryId: Long = chapter.entryId,
            bypassMerge: Boolean = false,
            startPositionMs: Long? = null,
        ): Intent {
            return Intent(context, VideoPlayerActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_VIDEO_ID, entry.id)
                putExtra(EXTRA_OWNER_VIDEO_ID, ownerEntryId)
                putExtra(EXTRA_EPISODE_ID, chapter.id)
                putExtra(EXTRA_BYPASS_MERGE, bypassMerge)
                startPositionMs?.let { putExtra(EXTRA_START_POSITION_MS, it) }
            }
        }
    }
}
