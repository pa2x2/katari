package eu.kanade.tachiyomi.ui.video.player.gesture

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.presentation.kit.shortcut.isCanceled
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerRemoteGuide

/**
 * A TV remote's OK and arrows, over the touch input for a TV that also has a mouse or a touchpad. They act on the
 * picture for as long as no control is framed, whether or not the controls show: OK plays and pauses or takes the skip
 * button that stands out, and held plays faster; Left and Right seek, and held move along the timeline; Up and Down go
 * to the controls, which have the keys from then until they hide.
 */
internal class RemoteVideoPlayerInput(private val touch: TouchVideoPlayerInput) :
    KeyedVideoPlayerInput,
    VideoPlayerInput by touch {
    override val byRemote = true

    private var target: VideoPlayerInputTarget? = null

    /** The key the picture took, whose repeats and release go to it too, wherever the frame is by then. */
    private var pressedKey: Key? = null

    @Composable
    override fun Picture(player: VideoPlayer, target: VideoPlayerInputTarget, modifier: Modifier) {
        DisposableEffect(target) {
            this@RemoteVideoPlayerInput.target = target
            onDispose {
                pressedKey = null
                this@RemoteVideoPlayerInput.target = null
            }
        }
        // Once a control is framed the bars hide on Back by themselves
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = target.controlsVisible && target.pictureHasKeys,
            onBackCompleted = target::hideControls,
        )
        touch.Picture(player, target, modifier)
    }

    @Composable
    override fun Guide(seekStepSeconds: Int, onDismiss: () -> Unit, modifier: Modifier) {
        VideoPlayerRemoteGuide(seekStepSeconds = seekStepSeconds, onDismiss = onDismiss, modifier = modifier)
    }

    override fun onKey(event: KeyEvent): Boolean {
        val target = target ?: return false
        val down = event.type == KeyEventType.KeyDown
        return when {
            event.key == pressedKey -> {
                if (down) onHeld(target, event.key) else onReleased(target, event)
                true
            }
            !down -> false
            target.pictureHasKeys && event.key in PictureKeys -> {
                pressedKey = event.key
                onPressed(target, event.key)
                true
            }
            else -> {
                // The controls wait for the person going through them
                target.registerControllerInteraction(showControls = false)
                false
            }
        }
    }

    private fun onPressed(target: VideoPlayerInputTarget, key: Key) {
        when (key) {
            Key.DirectionLeft -> target.seekStep(VideoPlayerSeekDirection.Backward)
            Key.DirectionRight -> target.seekStep(VideoPlayerSeekDirection.Forward)
            Key.DirectionUp, Key.DirectionDown -> target.goToControls()
        }
    }

    private fun onHeld(target: VideoPlayerInputTarget, key: Key) {
        when (key) {
            Key.DirectionLeft -> target.scrubStep(VideoPlayerSeekDirection.Backward)
            Key.DirectionRight -> target.scrubStep(VideoPlayerSeekDirection.Forward)
            in OkKeys -> if (target.speedBoostEligible) target.setSpeedBoostActive(true)
        }
    }

    private fun onReleased(target: VideoPlayerInputTarget, event: KeyEvent) {
        pressedKey = null
        target.finishScrub()
        if (event.key !in OkKeys) return
        when {
            target.speedBoostActive -> target.setSpeedBoostActive(false)
            event.isCanceled -> Unit
            target.skipStandsOut -> target.skip()
            else -> target.togglePlayback(showControls = true)
        }
    }
}

private val OkKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

private val PictureKeys = OkKeys + setOf(
    Key.DirectionLeft,
    Key.DirectionRight,
    Key.DirectionUp,
    Key.DirectionDown,
)
