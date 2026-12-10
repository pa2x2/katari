package eu.kanade.tachiyomi.ui.video.player.engine.exoplayer

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink

/**
 * A sink whose position runs the audio delay of [delays] ahead of the sound it plays. The audio renderer is the
 * player's clock, so the picture is drawn that far ahead of the sound, and the position the player reports stays the
 * picture's. The renderer never lets its clock go back outside a seek: a delay moved earlier holds the picture until
 * the sound has caught up, and one moved later drops the frames the picture skips.
 */
@OptIn(markerClass = [UnstableApi::class])
internal class DelayedAudioSink(
    sink: AudioSink,
    private val delays: WatchedDelays,
) : ForwardingAudioSink(sink) {
    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        val positionUs = super.getCurrentPositionUs(sourceEnded)
        return if (positionUs == AudioSink.CURRENT_POSITION_NOT_SET) positionUs else positionUs + delays.audioUs
    }
}
