package eu.kanade.tachiyomi.ui.video.player.gesture

import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerBarReach
import eu.kanade.tachiyomi.ui.video.player.timing.VideoPlayerTiming
import tachiyomi.domain.entry.model.PictureFraming

/**
 * What the viewer's input on the picture reads and drives: Android's touch gestures, and desktop's mouse and keys,
 * which also reach the commands after the picture's own. Each event reads it anew, so an implementation answers from
 * the screen's state at that moment rather than from values captured when it was built.
 */
internal interface VideoPlayerInputTarget {
    val subtitleEditorVisible: Boolean
    val controlsLocked: Boolean
    val controlsVisible: Boolean
    val settingsVisible: Boolean

    /** The series and episode, as a window's title names them. */
    val title: String
    val meansToPlay: Boolean

    /** The settings panel, the episode list or the subtitle editor is open over the picture, taking the keys. */
    val panelOpen: Boolean

    /** Whether keys act on the picture: nothing is open over it or stopped the video, and no control is framed. */
    val pictureHasKeys: Boolean

    /** Whether the volume and brightness meters would be seen now: they are drawn, and nothing lies over them. */
    val levelsInView: Boolean

    /** True while a seek gesture's feedback is up, when single taps on either side seek again. */
    val seekGestureModeActive: Boolean
    val speedBoostEligible: Boolean
    val speedBoostActive: Boolean

    /** Set when a double tap has seeked, so the release of that tap doesn't seek a second time. */
    var ignoreNextSeekTapUp: Boolean

    fun setSpeedBoostActive(active: Boolean)

    fun hideControls()

    fun registerControllerInteraction(showControls: Boolean)

    fun performGestureSeek(direction: VideoPlayerSeekDirection)

    fun sideGestureLevel(type: VideoPlayerSideGestureType): Int

    /** The levels a side gesture moves through; a drag the player's whole height crosses all of them. */
    fun sideGestureLevels(type: VideoPlayerSideGestureType): IntRange

    fun applySideGestureLevel(type: VideoPlayerSideGestureType, level: Int)

    /** Shows the volume a moment, as a side gesture does, after something else has set it. */
    fun showVolume()

    /** The video's shape, null until it has one. */
    val videoAspectRatio: Float?

    /** How far the controls' bars reach in from the player's edges, null until they have been laid out. */
    val barReach: VideoPlayerBarReach?

    /** The framing on screen, a pinch's preview included. */
    val pictureFraming: PictureFraming

    /** Shows [framing] while a gesture sets it, hiding the controls, which would cover the picture being framed. */
    fun previewPictureFraming(framing: PictureFraming)

    fun commitPictureFraming(framing: PictureFraming)

    /** What a tap on the picture does: it shows the controls or hides them, unless something over them is in use. */
    fun toggleControls() {
        val inUse = settingsVisible || subtitleEditorVisible || seekGestureModeActive
        if (speedBoostActive || (inUse && !controlsLocked)) return
        if (controlsVisible) hideControls() else registerControllerInteraction(true)
    }

    /** Plays or pauses, showing the controls when [showControls], or leaving them as they are. */
    fun togglePlayback(showControls: Boolean)

    /** The seek step setting, which [seekStep] seeks by. */
    val seekStepSeconds: Int

    /** Seeks one seek step, showing the seek chevrons and leaving the controls as they are. */
    fun seekStep(direction: VideoPlayerSeekDirection)

    /** Moves along the timeline while a key is held, seeking there on [finishScrub]. */
    fun scrubStep(direction: VideoPlayerSeekDirection)

    /** Ends what [scrubStep] began, if it did. */
    fun finishScrub()

    /** Puts the frame on an offer over the picture, or else on the controls, showing them. */
    fun goToControls()

    /** Whether the window has a full screen, as desktop's has. */
    val hasFullScreen: Boolean

    fun toggleFullScreen()

    /** Whether the player has a picture-in-picture window to move into from the keys, as desktop's has. */
    val hasPictureInPicture: Boolean

    fun enterPictureInPicture()

    /** Opens the settings panel at its start. */
    fun openSettings()

    /** Opens the settings panel at its start, or closes it while it shows. */
    fun toggleSettings()

    val episodesVisible: Boolean

    /** Opens the episode list, or closes it while it shows. */
    fun toggleEpisodes()

    /** Shows the stats for nerds over the picture, or hides them. */
    fun toggleStats()

    /** Mutes or unmutes the player's own volume, where the controls set it. */
    fun toggleMute()

    /** Moves the speed one step faster or slower, showing it a moment. */
    fun stepSpeed(faster: Boolean)

    /** True while paused with a player that steps frames. */
    val stepsFrames: Boolean

    fun stepFrame(forward: Boolean)

    /** Whether Previous and Next can ask for an episode now: there is one, and no other is opening. */
    val canPlayPreviousEpisode: Boolean
    val canPlayNextEpisode: Boolean

    fun previousEpisode()

    fun nextEpisode()

    /** The stream has subtitles to turn on and off. */
    val hasSubtitles: Boolean

    /** Turns subtitles off, or back on to the track last turned off, or else the first track. */
    fun toggleSubtitles()

    /** The stream has sound, whose timing can be set. */
    val hasSound: Boolean

    /**
     * Moves the playing subtitle or the sound, as [timing] says, a step later, or earlier, and shows the timing a
     * moment; nothing while what it moves has no timing to set, such as while no subtitle whose timing can be set plays.
     */
    fun stepTiming(timing: VideoPlayerTiming, later: Boolean)

    /** Skip shows for an intro, recap, credits or preview. */
    val skipOffered: Boolean

    /** The skip button shows for its own sake rather than along with the controls, so a remote's OK takes it. */
    val skipStandsOut: Boolean

    fun skip()
}
