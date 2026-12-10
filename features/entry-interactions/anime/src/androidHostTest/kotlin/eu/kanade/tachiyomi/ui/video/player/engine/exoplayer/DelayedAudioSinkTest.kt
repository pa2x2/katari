package eu.kanade.tachiyomi.ui.video.player.engine.exoplayer

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy
import java.nio.ByteBuffer
import java.nio.ByteOrder

// Host tests see the module's manifest, so Robolectric would follow its target SDK; its sandboxes from SDK 36 on fail to
// set up on this JDK (FileDescriptor internals).
@OptIn(markerClass = [UnstableApi::class])
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DelayedAudioSinkTest {

    @Test
    fun `the sound handed on after a seek starts at the seek target and runs on unbroken when the timing changes`() {
        val delays = WatchedDelays()
        val output = PartialSink()
        val sink = DelayedAudioSink(output.sink, delays)
        sink.configure(AudioSink.AudioSinkConfig.Builder(MONO_1KHZ).build())

        // A later sound: silence from the seek target, the sound itself 300 ms on.
        delays.audioUs = 300_000
        sink.flush()
        sink.play(buffer = 1, timeUs = 5_000_000)
        // Moved 500 ms earlier: the next 500 ms of sound is left out, the timestamps carry on.
        delays.audioUs = -200_000
        (2..7).forEach { sink.play(buffer = it, timeUs = 5_000_000 + (it - 1) * 100_000L) }
        output.handed shouldBe listOf(
            Handed(5_000_000, SILENCE),
            Handed(5_100_000, SILENCE),
            Handed(5_200_000, SILENCE),
            Handed(5_300_000, 1),
            Handed(5_400_000, 7),
        )

        // An earlier sound from the episode's start never hands on a time before it.
        output.handed.clear()
        sink.flush()
        (1..3).forEach { sink.play(buffer = it, timeUs = (it - 1) * 100_000L) }
        output.handed shouldBe listOf(Handed(0, 3))
    }

    /** Hands a 100 ms buffer of sound tagged [buffer] to the sink the way the audio renderer does, until it is taken. */
    private fun AudioSink.play(buffer: Int, timeUs: Long) {
        val sound = ByteBuffer.allocate(FRAMES_PER_BUFFER * FRAME_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        repeat(FRAMES_PER_BUFFER) { sound.putShort(buffer.toShort()) }
        sound.flip()
        repeat(MAX_CALLS) { if (handleBuffer(sound, timeUs, 1)) return }
        error("The buffer was never taken")
    }

    /**
     * A sink that, like Media3's, may take a buffer only in part and then requires that same buffer again. It records
     * each buffer it starts: its timestamp and the tag of its first frame.
     */
    private class PartialSink {
        val handed = mutableListOf<Handed>()
        private var partial: ByteBuffer? = null

        // The delayed sink calls only configure, flush and handleBuffer on it.
        private val unused = Proxy.newProxyInstance(
            AudioSink::class.java.classLoader,
            arrayOf(AudioSink::class.java),
        ) { _, _, _ -> null } as AudioSink

        val sink: AudioSink = object : ForwardingAudioSink(unused) {
            override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int) =
                take(buffer, presentationTimeUs)

            override fun flush() {
                partial = null
            }
        }

        private fun take(buffer: ByteBuffer, timeUs: Long): Boolean {
            val current = partial
            if (current == null) {
                handed += Handed(timeUs, buffer.getShort(buffer.position()).toInt())
            } else {
                check(buffer === current) { "A buffer taken in part must be handed again" }
            }
            buffer.position(buffer.position() + minOf(buffer.remaining(), TAKEN_PER_CALL))
            partial = buffer.takeIf { it.hasRemaining() }
            return partial == null
        }
    }

    private data class Handed(val timeUs: Long, val tag: Int)

    private companion object {
        const val SILENCE = 0
        const val FRAME_SIZE = 2
        const val FRAMES_PER_BUFFER = 100
        const val TAKEN_PER_CALL = 30 * FRAME_SIZE
        const val MAX_CALLS = 100
        val MONO_1KHZ: Format = Format.Builder()
            .setSampleMimeType(MimeTypes.AUDIO_RAW)
            .setPcmEncoding(C.ENCODING_PCM_16BIT)
            .setChannelCount(1)
            .setSampleRate(1_000)
            .build()
    }
}
