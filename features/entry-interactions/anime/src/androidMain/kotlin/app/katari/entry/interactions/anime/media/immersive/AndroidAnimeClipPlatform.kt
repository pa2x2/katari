package app.katari.entry.interactions.anime.media.immersive

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.ui.video.player.mediacontrols.VideoMetadata
import eu.kanade.tachiyomi.ui.video.player.surface.AndroidVideoSurfaces
import tachiyomi.core.common.preference.Preference

/**
 * Android's feed clips, worked by touch. The window keeps the screen on while a clip plays, and raising the media volume
 * unmutes the feed.
 */
internal object AndroidAnimeClipPlatform : AnimeClipPlatform {
    override val surfaces = AndroidVideoSurfaces

    override val input = TouchAnimeClipInput

    // The device's media volume rules clips, as it does the player
    override val playerVolume: Preference<Int>? = null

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
