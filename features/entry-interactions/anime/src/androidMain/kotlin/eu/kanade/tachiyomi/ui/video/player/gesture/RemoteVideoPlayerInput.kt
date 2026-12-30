package eu.kanade.tachiyomi.ui.video.player.gesture

import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerRemoteGuide

/**
 * A TV remote's OK and arrows, over the touch input for a TV that also has a mouse or a touchpad. They act on the
 * picture for as long as no control is framed, whether or not the controls show: OK plays and pauses or takes the skip
 * button that stands out, and held plays faster; Left and Right seek, and held move along the timeline; Up and Down go
 * to the controls, which have the keys from then until they hide.
 */
internal class RemoteVideoPlayerInput : VideoPlayerInput by TouchVideoPlayerInput {
    override val byRemote = true

    private var target: VideoPlayerInputTarget? = null

    /** The key the picture took, whose repeats and release go to it too, wherever the frame is by then. */
    private var pressedKey: Int? = null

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
        TouchVideoPlayerInput.Picture(player, target, modifier)
    }

    @Composable
    override fun Guide(seekStepSeconds: Int, onDismiss: () -> Unit, modifier: Modifier) {
        VideoPlayerRemoteGuide(seekStepSeconds = seekStepSeconds, onDismiss = onDismiss, modifier = modifier)
    }

    /** Takes [event] where it is for the picture; otherwise it is the screen's. */
    fun onKey(event: KeyEvent): Boolean {
        val target = target ?: return false
        val down = event.action == KeyEvent.ACTION_DOWN
        return when {
            event.keyCode == pressedKey -> {
                if (down) onHeld(target, event.keyCode) else onReleased(target, event)
                true
            }
            !down -> false
            target.pictureHasKeys && event.keyCode in PictureKeys -> {
                pressedKey = event.keyCode
                onPressed(target, event.keyCode)
                true
            }
            else -> {
                // The controls wait for the person going through them
                target.registerControllerInteraction(showControls = false)
                false
            }
        }
    }

    private fun onPressed(target: VideoPlayerInputTarget, keyCode: Int) {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> target.seekStep(VideoPlayerSeekDirection.Backward)
            KeyEvent.KEYCODE_DPAD_RIGHT -> target.seekStep(VideoPlayerSeekDirection.Forward)
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> target.goToControls()
        }
    }

    private fun onHeld(target: VideoPlayerInputTarget, keyCode: Int) {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> target.scrubStep(VideoPlayerSeekDirection.Backward)
            KeyEvent.KEYCODE_DPAD_RIGHT -> target.scrubStep(VideoPlayerSeekDirection.Forward)
            in OkKeys -> if (target.speedBoostEligible) target.setSpeedBoostActive(true)
        }
    }

    private fun onReleased(target: VideoPlayerInputTarget, event: KeyEvent) {
        pressedKey = null
        target.finishScrub()
        if (event.keyCode !in OkKeys) return
        when {
            target.speedBoostActive -> target.setSpeedBoostActive(false)
            event.isCanceled -> Unit
            target.skipStandsOut -> target.skip()
            else -> target.togglePlayback(showControls = true)
        }
    }
}

private val OkKeys = setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER)

private val PictureKeys = OkKeys + setOf(
    KeyEvent.KEYCODE_DPAD_LEFT,
    KeyEvent.KEYCODE_DPAD_RIGHT,
    KeyEvent.KEYCODE_DPAD_UP,
    KeyEvent.KEYCODE_DPAD_DOWN,
)
