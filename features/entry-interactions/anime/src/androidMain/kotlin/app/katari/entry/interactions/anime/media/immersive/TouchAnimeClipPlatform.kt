package app.katari.entry.interactions.anime.media.immersive

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.ui.video.player.mediacontrols.VideoMetadata
import eu.kanade.tachiyomi.ui.video.player.surface.VideoSurface
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.entry.model.PictureFraming

/**
 * Android's feed clips: a tap plays or pauses at once, as in Reels and Shorts, with no double tap to wait for; the
 * timeline seeks. Holding plays at 2×.
 * The window keeps the screen on while a clip plays, and raising the media volume unmutes the feed.
 */
internal object TouchAnimeClipPlatform : AnimeClipPlatform {
    // The device's media volume rules clips, as it does the player
    override val playerVolume: Preference<Int>? = null

    @Composable
    override fun Picture(player: VideoPlayer, aspectRatio: Float?, target: AnimeClipInputTarget, modifier: Modifier) {
        Box(modifier = modifier) {
            VideoSurface(
                player = player,
                framing = { PictureFraming.Fit },
                aspectRatio = { aspectRatio },
                modifier = Modifier.fillMaxSize(),
            )
            Box(modifier = Modifier.fillMaxSize().clipTouchGestures(target))
        }
    }

    // Android's media session belongs to the player, which plays on in the background; a clip stops once it isn't seen
    @Composable
    override fun MediaControls(player: VideoPlayer, metadata: VideoMetadata, target: AnimeClipInputTarget) = Unit

    @Composable
    override fun UnmuteOnVolumeRaise(active: Boolean, muted: Boolean, onUnmute: () -> Unit) {
        val context = LocalContext.current
        val latestMuted by rememberUpdatedState(muted)
        val latestOnUnmute by rememberUpdatedState(onUnmute)
        val audioManager = remember(context) {
            context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        }
        DisposableEffect(active, audioManager) {
            if (!active) return@DisposableEffect onDispose {}

            var previousVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val volumeObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    if (latestMuted && currentVolume > previousVolume) latestOnUnmute()
                    previousVolume = currentVolume
                }
            }
            context.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                volumeObserver,
            )
            onDispose { context.contentResolver.unregisterContentObserver(volumeObserver) }
        }
    }
}

private fun Modifier.clipTouchGestures(target: AnimeClipInputTarget): Modifier = pointerInput(target) {
    // A tap is told as soon as the finger lifts, before the press below ends, so a hold marks itself as it starts
    var held = false
    detectTapGestures(
        onTap = { if (!held) target.togglePlayback() },
        onPress = {
            held = false
            coroutineScope {
                val boostJob = launch {
                    delay(SPEED_BOOST_PRESS_DELAY_MS)
                    held = true
                    target.setSpeedBoost(true)
                }
                try {
                    tryAwaitRelease()
                } finally {
                    boostJob.cancel()
                    if (held) target.setSpeedBoost(false)
                }
            }
        },
    )
}

private const val SPEED_BOOST_PRESS_DELAY_MS = 350L
