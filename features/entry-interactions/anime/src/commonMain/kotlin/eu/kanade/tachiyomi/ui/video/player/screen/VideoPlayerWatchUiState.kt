package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerBarReach
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerSeekDirection
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerSeekFeedbackState
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerSideGestureFeedbackState
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerSideGestureType
import eu.kanade.tachiyomi.ui.video.player.gesture.nextVideoPlayerSeekFeedbackState
import eu.kanade.tachiyomi.ui.video.player.picture.VideoPictureEnhancement
import eu.kanade.tachiyomi.ui.video.player.playback.VideoPlayerPlaybackSnapshot
import eu.kanade.tachiyomi.ui.video.player.subtitle.VideoSubtitleAppearance
import eu.kanade.tachiyomi.ui.video.player.timing.TimingKeyStep
import eu.kanade.tachiyomi.ui.video.player.timing.VideoPlayerTiming
import tachiyomi.domain.entry.model.PictureFraming

/**
 * The watch screen's state for one stream: what is open over the video, scrubbing, the latest playback snapshot and
 * gesture feedback. The screen makes a new one whenever the episode or stream changes, which starts every value over.
 */
@Stable
internal class VideoPlayerWatchUiState(
    subtitleAppearance: VideoSubtitleAppearance,
    resumePositionMs: Long,
) {
    var controlsVisible by mutableStateOf(true)
    var startupOverlayVisible by mutableStateOf(true)

    /** A frame reached the screen. The startup overlay also goes when the player fails before one does. */
    var frameShown by mutableStateOf(false)
    var settingsVisible by mutableStateOf(false)

    /** The size in pixels of the area the picture is shown in, for the scale the settings say it's upscaled by. */
    var pictureAreaSize by mutableStateOf(IntSize.Zero)
    var episodesDrawerVisible by mutableStateOf(false)
    var subtitleEditorVisible by mutableStateOf(false)

    /** The timing whose bar shows over the video, from Settings' Adjust until ✓ closes it; one at a time. */
    var timingBar by mutableStateOf<VideoPlayerTiming?>(null)

    /** The step a key last made to a timing, each showing the timing a moment; null before the first. */
    var timingKeyStep by mutableStateOf<TimingKeyStep?>(null)

    /** Puts back the settings ⋮ › Reset just reset, offered over the video a moment; null when there is none. */
    var settingsResetUndo by mutableStateOf<(suspend () -> Unit)?>(null)

    /** The note that a watched episode went on from its place, with Start over, has had its moment or was closed. */
    var watchedPlaceSeen by mutableStateOf(false)

    /** The series' upscaling that keeps dropping frames, offered over the video a moment with its lighter one. */
    var lighterUpscaling by mutableStateOf<VideoPictureEnhancement.LighterUpscaling?>(null)

    /** How many times a key has stepped the speed, each showing the speed a moment. */
    var speedKeySteps by mutableIntStateOf(0)
    var subtitleEditorDraft by mutableStateOf(subtitleAppearance)
    var subtitleEditorKeepsInPicture by mutableStateOf(false)
    var resumePlaybackAfterSubtitleEditor by mutableStateOf(false)
    var isScrubbing by mutableStateOf(false)
    var scrubPositionMs by mutableStateOf(resumePositionMs.coerceAtLeast(0L))
    var playbackSnapshot by mutableStateOf(
        VideoPlayerPlaybackSnapshot(
            positionMs = resumePositionMs.coerceAtLeast(0L),
        ),
    )

    /** Bumped by every interaction with the controls, which restarts their auto-hide delay. */
    var controllerInteractionSequence by mutableStateOf(0L)

    /**
     * The [controllerInteractionSequence] a paused start showed the controls at. They stay up until the next interaction
     * moves the sequence on, as the showcase captures them over the paused frame for longer than the auto-hide delay.
     * Null without a paused start.
     */
    var controlsHeldAtInteraction by mutableStateOf<Long?>(null)

    var seekFeedbackState by mutableStateOf<VideoPlayerSeekFeedbackState?>(null)
    var ignoreNextGestureSeekTapUp by mutableStateOf(false)
    var sideGestureFeedbackState by mutableStateOf<VideoPlayerSideGestureFeedbackState?>(null)

    /**
     * The latest pointer over the player is a mouse, which then hovers where the platform's own input doesn't, as with
     * a mouse on Android; a touch hands the player back to touch. It changes only while no pointer is pressed.
     */
    var mousePointer by mutableStateOf(false)

    /** A mouse rests on one of the controls, which keeps them from hiding after a while. */
    var pointerOverControls by mutableStateOf(false)

    /** How far the bars reach in from the player's edges; null until they have been laid out. */
    var barReach by mutableStateOf<VideoPlayerBarReach?>(null)

    /**
     * Where the controls along the bottom are in the window, following them as they move: the bottom panel and the skip
     * button over its end; empty while neither shows.
     */
    var bottomControls by mutableStateOf<List<Rect>>(emptyList())

    /** Where a mouse is over the timeline; null while it isn't. */
    var timelinePointerMs by mutableStateOf<Long?>(null)

    /** Where the timeline previews a hovering mouse, once it has rested on the bar; null while it doesn't. */
    var timelineHoverMs by mutableStateOf<Long?>(null)

    /** What a pinch shows until its fingers lift and the framing it saved reaches the screen. */
    var picturePreview by mutableStateOf<PictureFraming?>(null)

    private var seekFeedbackSequence by mutableStateOf(0L)
    private var sideGestureFeedbackSequence by mutableStateOf(0L)

    fun registerControllerInteraction(shouldShowControls: Boolean) {
        if (shouldShowControls) {
            controlsVisible = true
        }
        controllerInteractionSequence += 1L
    }

    fun triggerSeekFeedback(direction: VideoPlayerSeekDirection, movedMs: Long, hidePlayerChrome: Boolean) {
        seekFeedbackSequence += 1L
        seekFeedbackState = nextVideoPlayerSeekFeedbackState(
            previousState = seekFeedbackState,
            direction = direction,
            movedMs = movedMs,
            hidePlayerChrome = hidePlayerChrome,
            sequence = seekFeedbackSequence,
            updatedAtMillis = System.currentTimeMillis(),
        )
    }

    fun triggerSideGestureFeedback(
        type: VideoPlayerSideGestureType,
        level: Int,
        levels: IntRange,
        normalLevels: IntRange,
        boostPercent: Int? = null,
    ) {
        sideGestureFeedbackSequence += 1L
        sideGestureFeedbackState = VideoPlayerSideGestureFeedbackState(
            type = type,
            level = level,
            levels = levels,
            normalLevels = normalLevels,
            boostPercent = boostPercent,
            sequence = sideGestureFeedbackSequence,
        )
    }
}
