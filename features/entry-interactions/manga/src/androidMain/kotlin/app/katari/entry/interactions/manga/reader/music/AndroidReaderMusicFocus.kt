package app.katari.entry.interactions.manga.reader.music

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat

/**
 * Audio focus for music, held while any track plays. It pauses itself for a moment's loss and lowers itself for a
 * sound over it rather than letting the system duck it, so the reader can keep its read-aloud above the music instead
 * of pausing for it; headphones coming out stop it, as they stop every music player.
 */
internal class AndroidReaderMusicFocus(private val context: Application) : ReaderMusicFocus {
    private val audioManager by lazy { context.getSystemService(AudioManager::class.java) }
    private val request by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener(::onFocusChanged, Handler(Looper.getMainLooper()))
            .build()
    }
    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) onChange(ReaderMusicFocusChange.Lost)
        }
    }

    private var held = false
    private var onChange: (ReaderMusicFocusChange) -> Unit = {}

    override fun request(onChange: (ReaderMusicFocusChange) -> Unit): Boolean {
        this.onChange = onChange
        val granted = try {
            audioManager?.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } catch (_: RuntimeException) {
            false
        }
        if (granted && !held) {
            ContextCompat.registerReceiver(
                context,
                noisy,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        held = granted
        return granted
    }

    override fun release() {
        if (!held) return
        held = false
        context.unregisterReceiver(noisy)
        try {
            audioManager?.abandonAudioFocusRequest(request)
        } catch (_: RuntimeException) {
            // The focus is treated as given up here either way.
        }
    }

    private fun onFocusChanged(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> onChange(ReaderMusicFocusChange.Lost)
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> onChange(ReaderMusicFocusChange.LostForNow)
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> onChange(ReaderMusicFocusChange.Quieter)
            AudioManager.AUDIOFOCUS_GAIN -> onChange(ReaderMusicFocusChange.Regained)
        }
    }
}
