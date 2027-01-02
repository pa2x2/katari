package eu.kanade.tachiyomi.ui.video.player.window

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import app.katari.core.common.device.isTv
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.entry.interactions.settings.AnimePlayerDevicePreferences
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.entry.interactions.viewer.window.ViewerWindow
import app.katari.video.engine.mpv.MpvVideoEngine
import app.katari.video.engine.mpv.addon.MpvAddon
import app.katari.video.engine.mpv.install.MpvAddonInstallation
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.ui.video.player.audio.deviceSoundOutputs
import eu.kanade.tachiyomi.ui.video.player.background.VideoPlayerBackgroundPlayback
import eu.kanade.tachiyomi.ui.video.player.brightness.WindowBrightness
import eu.kanade.tachiyomi.ui.video.player.engine.InstalledMpvAddonEngine
import eu.kanade.tachiyomi.ui.video.player.gesture.HandheldVideoPlayerInput
import eu.kanade.tachiyomi.ui.video.player.gesture.RemoteVideoPlayerInput
import eu.kanade.tachiyomi.ui.video.player.gesture.TouchVideoPlayerInput
import eu.kanade.tachiyomi.ui.video.player.gesture.VolumeKeys
import eu.kanade.tachiyomi.ui.video.player.pip.ActivityPictureInPicture
import eu.kanade.tachiyomi.ui.video.player.surface.AndroidVideoSurfaces
import eu.kanade.tachiyomi.ui.video.player.volume.DeviceStreamVolume
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource

/**
 * The player's Android side: touch or a TV's remote, the device's volume and the window's brightness, the system's
 * picture-in-picture, playing on in the background, and mpv from its add-on. The activity the player fills says when
 * the viewer leaves it, which pauses the video unless it plays on in one of those two.
 */
@Inject
internal class ActivityVideoPlayerPlatform(
    private val mpvEngine: MpvVideoEngine,
    private val mpvAddon: MpvAddon,
    private val mpvAddonInstallation: MpvAddonInstallation,
    private val devicePreferences: AnimePlayerDevicePreferences,
    private val networkConnectivity: NetworkConnectivity,
) : VideoPlayerPlatform {
    @Composable
    override fun rememberParts(visit: VideoPlayerVisit): VideoPlayerParts {
        val activity = checkNotNull(LocalActivity.current as? ComponentActivity) { "The player fills an activity" }
        val window = checkNotNull(visit.window) { "The player has the activity's window to itself" }
        val owned = remember(visit, activity) { ActivityParts(visit, activity, devicePreferences) }
        DisposableEffect(owned) {
            val following = owned.follow(window)
            onDispose(following::close)
        }
        return remember(owned) { parts(visit, activity, owned) }
    }

    private fun parts(visit: VideoPlayerVisit, activity: ComponentActivity, owned: ActivityParts) = VideoPlayerParts(
        input = owned.input,
        surfaces = AndroidVideoSurfaces,
        pictureInPicture = owned.pictureInPicture,
        mediaControls = owned.background,
        volume = owned.volume,
        volumeControl = null,
        brightness = owned.brightness,
        soundOutputs = deviceSoundOutputs(activity, activity.audioManager),
        orientation = if (owned.byRemote) null else ActivityOrientationRequests(activity),
        mpvAddon = InstalledMpvAddonEngine(
            engine = mpvEngine,
            addon = mpvAddon,
            installation = mpvAddonInstallation,
            networkConnectivity = networkConnectivity,
            onOpenSettings = {
                visit.navigation().openSettings(
                    AnimePlayerPreferences.PROVIDER_ID,
                    highlight = activity.stringResource(MR.strings.mpv_addon),
                )
            },
        ),
    )
}

/** The parts of [visit] that [activity] moves along, from [follow] until its result is closed. */
private class ActivityParts(
    private val visit: VideoPlayerVisit,
    private val activity: ComponentActivity,
    devicePreferences: AnimePlayerDevicePreferences,
) {
    val byRemote = activity.isTv
    val volume = DeviceStreamVolume(activity.audioManager)
    val input = TouchVideoPlayerInput(AndroidVideoSurfaces).let { touch ->
        if (byRemote) RemoteVideoPlayerInput(touch) else HandheldVideoPlayerInput(touch, volume)
    }
    val pictureInPicture = ActivityPictureInPicture(activity) { visit.playback.player }
    val background = VideoPlayerBackgroundPlayback(activity)
    val brightness = WindowBrightness(activity.window, activity.contentResolver, devicePreferences)
        .apply { restore() }

    fun follow(window: ViewerWindow): AutoCloseable {
        val lifecycle = Following()
        val onLeave = Runnable(pictureInPicture::onUserLeaveHint)
        val onPictureInPicture =
            Consumer<PictureInPictureModeChangedInfo> { onModeChanged(it.isInPictureInPictureMode) }
        val onIntent = Consumer<Intent> { intent ->
            activity.pausedStartPositionMs(intent)?.let { visit.state.pendingPausedStartMs = it }
        }
        activity.lifecycle.addObserver(lifecycle)
        activity.addOnUserLeaveHintListener(onLeave)
        activity.addOnPictureInPictureModeChangedListener(onPictureInPicture)
        activity.addOnNewIntentListener(onIntent)
        brightness.registerObserver()
        pictureInPicture.registerActionReceiver()
        val keys = window.takeKeys(::onKey)
        return AutoCloseable {
            keys.close()
            activity.lifecycle.removeObserver(lifecycle)
            activity.removeOnUserLeaveHintListener(onLeave)
            activity.removeOnPictureInPictureModeChangedListener(onPictureInPicture)
            activity.removeOnNewIntentListener(onIntent)
            brightness.unregisterObserver()
            pictureInPicture.unregisterActionReceiver()
            background.release()
        }
    }

    private fun onKey(event: KeyEvent): Boolean {
        val handled = input.onKey(event)
        // The system has set the volume by the time a button it was left to is let go
        if (event.type == KeyEventType.KeyUp && event.key in VolumeKeys) volume.sync(visit.playback.player)
        return handled
    }

    private fun onModeChanged(isInPictureInPictureMode: Boolean) {
        pictureInPicture.onModeChanged(isInPictureInPictureMode)
        // Closing the picture-in-picture window stops the activity while it is still in picture-in-picture, which let
        // the video play on. The mode ends afterwards, with the activity already stopped.
        if (!isInPictureInPictureMode && !activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) onLeft()
    }

    private fun onLeft() {
        if (pictureInPicture.pausesOnStop && !background.enabled) visit.playback.player?.pause()
        visit.playback.flush()
    }

    private inner class Following : DefaultLifecycleObserver {
        override fun onResume(owner: LifecycleOwner) {
            val settings = visit.settings
            background.setEnabled(settings.backgroundPlayback.resolveProfile().effectiveValue)
            pictureInPicture.onResume(autoEnter = settings.autoEnterPictureInPicture.resolveProfile().effectiveValue)
            brightness.sync()
            volume.sync(visit.playback.player)
        }

        override fun onPause(owner: LifecycleOwner) = visit.playback.flush()

        override fun onStop(owner: LifecycleOwner) {
            brightness.remember()
            onLeft()
        }
    }
}

private val Context.audioManager get() = getSystemService(Context.AUDIO_SERVICE) as AudioManager
