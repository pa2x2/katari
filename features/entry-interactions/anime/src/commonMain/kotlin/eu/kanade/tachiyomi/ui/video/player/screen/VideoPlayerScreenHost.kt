package eu.kanade.tachiyomi.ui.video.player.screen

import app.katari.core.platform.clipboard.TextClipboard
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.entry.interactions.source.EntryChildWebViewAction
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.presentation.kit.window.WindowFullScreen
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerOrientationRequests
import eu.kanade.tachiyomi.ui.video.player.audio.VideoPlayerAudioTiming
import eu.kanade.tachiyomi.ui.video.player.brightness.VideoPlayerBrightness
import eu.kanade.tachiyomi.ui.video.player.engine.VideoPlayerEngines
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerInput
import eu.kanade.tachiyomi.ui.video.player.mediacontrols.VideoPlayerMediaControls
import eu.kanade.tachiyomi.ui.video.player.picture.VideoPictureEnhancement
import eu.kanade.tachiyomi.ui.video.player.pip.VideoPlayerPictureInPicture
import eu.kanade.tachiyomi.ui.video.player.playback.VideoPlayerPlaybackController
import eu.kanade.tachiyomi.ui.video.player.recovery.VideoProblemAction
import eu.kanade.tachiyomi.ui.video.player.surface.SeekPreviewSurface
import eu.kanade.tachiyomi.ui.video.player.volume.VideoPlayerVolume
import eu.kanade.tachiyomi.ui.video.player.volume.VideoPlayerVolumeControl

/**
 * What the player screen gets from the platform that hosts it: the owners that outlive each episode's composition, the
 * visit's state and settings, what the platform does its own way, and the actions that reach outside the screen.
 */
internal class VideoPlayerScreenHost(
    val engines: VideoPlayerEngines,
    val preferences: AnimePlayerPreferences,
    val settings: VideoPlayerSettingBindings,
    val visit: VideoPlayerVisitState,
    val playback: VideoPlayerPlaybackController,
    val input: VideoPlayerInput,
    val seekPreviewSurface: SeekPreviewSurface,
    val pictureInPicture: VideoPlayerPictureInPicture,
    val mediaControls: VideoPlayerMediaControls,
    val volume: VideoPlayerVolume,
    val audioTiming: VideoPlayerAudioTiming,
    /** The volume button and slider in the controls; null where the device's volume is set outside the player. */
    val volumeControl: VideoPlayerVolumeControl?,
    /** The window's full screen, for the controls' full-screen button; null where windows have none, as on Android. */
    val fullScreen: WindowFullScreen?,
    val brightness: VideoPlayerBrightness,
    val pictureEnhancement: VideoPictureEnhancement,
    /**
     * Whether the settings panel offers a slider for the [brightness]'s extra dim: on desktop, where it is otherwise
     * set only by Shift with the wheel or the arrows, which nothing on the screen shows; Android's swipe is found as
     * its brightness is.
     */
    val extraDimInSettings: Boolean,
    /** Null where the window doesn't turn, as on desktop and a TV, which leaves out the rotate button. */
    val orientation: VideoPlayerOrientationRequests?,
    /** Whether the controls can be locked against stray touches; desktop and a TV have none to lock them against. */
    val locksControls: Boolean,
    val clipboard: TextClipboard,
    /** What the episode's web menu offers, which leaves out what the platform can't do, such as sharing on desktop. */
    val webViewActions: List<EntryChildWebViewAction>,
    val onClose: () -> Unit,
    /** Leaves the player for the details page of the title it shows. */
    val onOpenEntry: () -> Unit,
    /** Leaves the player for another title, picked at the end of the one it shows. */
    val onOpenRelated: (entryId: Long) -> Unit,
    /** Hides the system bars again where the platform shows them over the player. */
    val onHideSystemUi: () -> Unit,
    /** The player's own settings screen, from the settings sheet's menu. */
    val onOpenDefaultSettings: () -> Unit,
    /** Leaves the player for the screen that fixes why the episode couldn't open. */
    val onProblemAction: (VideoProblemAction) -> Unit,
    val onOpenWebView: (
        action: EntryChildWebViewAction,
        resolution: EntryChildWebViewResolution.Available,
        title: String,
    ) -> Unit,
)
