package app.katari.android.audio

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
import app.katari.core.platform.audio.AudioFocus
import app.katari.core.platform.audio.AudioFocusChange
import app.katari.core.platform.audio.AudioFocusHold
import app.katari.core.platform.audio.FocusedSound
import dev.zacsweers.metro.Inject

@Inject
class AndroidAudioFocus(private val application: Application) : AudioFocus {
    override fun of(sound: FocusedSound): AudioFocusHold = when (sound) {
        FocusedSound.Speech -> AndroidAudioFocusHold(
            context = application,
            gain = AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
            contentType = AudioAttributes.CONTENT_TYPE_SPEECH,
            stopsWithHeadphones = false,
        )
        FocusedSound.Music -> AndroidAudioFocusHold(
            context = application,
            gain = AudioManager.AUDIOFOCUS_GAIN,
            contentType = AudioAttributes.CONTENT_TYPE_MUSIC,
            stopsWithHeadphones = true,
        )
    }
}

/**
 * Players lower or pause themselves for a sound over theirs rather than letting the system duck them, so the reader can
 * keep its read-aloud above the music instead of pausing for it.
 */
private class AndroidAudioFocusHold(
    private val context: Application,
    gain: Int,
    contentType: Int,
    private val stopsWithHeadphones: Boolean,
) : AudioFocusHold {
    private val audioManager by lazy { context.getSystemService(AudioManager::class.java) }
    private val request by lazy {
        AudioFocusRequest.Builder(gain)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(contentType)
                    .build(),
            )
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener(::onFocusChanged, Handler(Looper.getMainLooper()))
            .build()
    }

    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) onChange(AudioFocusChange.Lost)
        }
    }
    private var listensForHeadphones = false
    private var held = false
    private var onChange: (AudioFocusChange) -> Unit = {}

    override fun take(onChange: (AudioFocusChange) -> Unit): Boolean {
        this.onChange = onChange
        held = try {
            audioManager?.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } catch (_: RuntimeException) {
            false
        }
        if (held && stopsWithHeadphones && !listensForHeadphones) {
            listensForHeadphones = true
            ContextCompat.registerReceiver(
                context,
                noisy,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        return held
    }

    override fun release() {
        if (listensForHeadphones) {
            listensForHeadphones = false
            context.unregisterReceiver(noisy)
        }
        if (!held) return
        held = false
        try {
            audioManager?.abandonAudioFocusRequest(request)
        } catch (_: RuntimeException) {
            // The focus is treated as given up here either way.
        }
    }

    private fun onFocusChanged(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> onChange(AudioFocusChange.Lost)
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> onChange(AudioFocusChange.LostForNow)
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> onChange(AudioFocusChange.Quieter)
            AudioManager.AUDIOFOCUS_GAIN -> onChange(AudioFocusChange.Regained)
        }
    }
}
