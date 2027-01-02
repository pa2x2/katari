package eu.kanade.tachiyomi.ui.video.player.gesture

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.ui.video.player.volume.DeviceStreamVolume

/**
 * A phone's or tablet's volume buttons, over the touch input. They set the volume here, so that the player's meter
 * shows it in place of the system's bar. While the meter wouldn't be seen, or they are for another volume than the
 * video's, they are left to the system and its bar.
 */
internal class HandheldVideoPlayerInput(
    private val touch: TouchVideoPlayerInput,
    private val volume: DeviceStreamVolume,
) : KeyedVideoPlayerInput,
    VideoPlayerInput by touch {
    private var picture: WatchedPicture? = null

    /** The button whose last press was taken here, so its release is too. */
    private var takenKey: Key? = null

    /** Whether holding the button may boost: a hold that began below full volume stops there. */
    private var boosts = false

    @Composable
    override fun Picture(player: VideoPlayer, target: VideoPlayerInputTarget, modifier: Modifier) {
        DisposableEffect(player, target) {
            val shown = WatchedPicture(player, target)
            picture = shown
            onDispose { if (picture === shown) picture = null }
        }
        touch.Picture(player, target, modifier)
    }

    override fun onKey(event: KeyEvent): Boolean {
        if (event.key !in VolumeKeys) return false
        if (event.type == KeyEventType.KeyUp) {
            val taken = takenKey == event.key
            takenKey = null
            return taken
        }
        val picture = picture?.takeIf { it.target.levelsInView && volume.setByButtons }
        takenKey = event.key.takeIf { picture != null }
        if (picture == null) return false
        onPressed(picture, event.key, held = event.nativeKeyEvent.repeatCount > 0)
        return true
    }

    private fun onPressed(picture: WatchedPicture, key: Key, held: Boolean) {
        val (player, target) = picture
        volume.sync(player)
        if (!held) boosts = volume.isFull
        val shows = when (key) {
            Key.VolumeUp -> volume.raise(player, boosts)
            Key.VolumeDown -> {
                volume.lower(player)
                true
            }
            else -> {
                if (!held) volume.toggleMute(player)
                true
            }
        }
        if (shows) target.showVolume()
    }

    private data class WatchedPicture(val player: VideoPlayer, val target: VideoPlayerInputTarget)
}

internal val VolumeKeys =
    setOf(Key.VolumeUp, Key.VolumeDown, Key.VolumeMute)
