package eu.kanade.tachiyomi.ui.video.player.audio

import app.katari.entry.interactions.settings.AnimePlayerDevicePreferences
import eu.kanade.tachiyomi.ui.video.player.timing.TIMING_STEP_MS
import eu.kanade.tachiyomi.ui.video.player.timing.VideoPlayerTiming
import eu.kanade.tachiyomi.ui.video.player.timing.steppedTiming
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * The audio timing of the sound output the player plays on, the last of [outputs] (D004). Each output on the device
 * keeps its own, since the delay mostly comes from where the sound plays, and it stays on the device. When the sound
 * moves to another output that has a timing, [outputNotice] tells of it, as the sound then moves with no other sign.
 */
internal class VideoPlayerAudioTiming(
    scope: CoroutineScope,
    outputs: Flow<SoundOutput>,
    private val preferences: AnimePlayerDevicePreferences,
) {
    private val mutableState = MutableStateFlow(AudioTimingState())
    val state: StateFlow<AudioTimingState> = mutableState.asStateFlow()

    private val mutableOutputNotice = MutableStateFlow<AudioOutputNotice?>(null)
    val outputNotice: StateFlow<AudioOutputNotice?> = mutableOutputNotice.asStateFlow()

    init {
        scope.launch {
            outputs.distinctUntilChanged().collect { output ->
                val changed = mutableState.value.output != null
                val delayMs = preferences.audioTiming(output.key).get()
                mutableState.value = AudioTimingState(output, delayMs)
                mutableOutputNotice.value = output.name
                    ?.takeIf { changed && delayMs != 0L }
                    ?.let { AudioOutputNotice(it, delayMs) }
            }
        }
    }

    /** Sets the playing output's timing to [delayMs], or none at 0. */
    fun set(delayMs: Long) {
        val current = mutableState.value
        val output = current.output ?: return
        if (current.delayMs == delayMs) return
        mutableState.value = current.copy(delayMs = delayMs)
        mutableOutputNotice.value = null
        val preference = preferences.audioTiming(output.key)
        if (delayMs == 0L) preference.delete() else preference.set(delayMs)
    }

    /** Moves the sound [steps] steps later, or earlier when negative, from the timing as it is now. */
    fun step(steps: Int) {
        set(steppedTiming(mutableState.value.delayMs + steps * TIMING_STEP_MS, VideoPlayerTiming.Audio))
    }

    fun dismissOutputNotice() {
        mutableOutputNotice.value = null
    }
}

/** The timing of [output], how much later its sound plays than the picture; null [output] until it is known. */
internal data class AudioTimingState(
    val output: SoundOutput? = null,
    val delayMs: Long = 0L,
) {
    val adjustable: Boolean
        get() = output != null
}

/** The sound moved to the output named [outputName], which plays it [delayMs] late. */
internal data class AudioOutputNotice(
    val outputName: String,
    val delayMs: Long,
)
