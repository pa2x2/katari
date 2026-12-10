package eu.kanade.tachiyomi.ui.video.player.engine.exoplayer

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * A sink that plays the sound the audio delay of [delays] late, by moving the sound along its own timeline: silence
 * goes in ahead of it for a later sound, and its start is left out for an earlier one, while the timestamps the sink
 * is handed run on unbroken. The audio clock the picture follows keeps those timestamps, so seeks land where asked
 * and the reported position stays the picture's. The delay is put in after every flush, and again whenever it
 * changes, when the sound goes quiet or skips ahead by the change while the picture plays on.
 *
 * Only decoded (PCM) sound can be moved this way. Sound passed through encoded, such as to an HDMI receiver, plays on
 * time.
 */
@OptIn(markerClass = [UnstableApi::class])
internal class DelayedAudioSink(
    sink: AudioSink,
    private val delays: WatchedDelays,
) : ForwardingAudioSink(sink) {
    private var layout: PcmLayout? = null
    private var silenceChunk: ByteBuffer? = null

    /** How far the sound handed on since the last flush runs behind its timestamps: silence adds to it, sound left out takes from it. */
    private var appliedUs = 0L

    /** Silence the sink has taken only part of. The sink requires it to be handed again until it is all taken. */
    private var silence: ByteBuffer? = null
    private var silenceTimeUs = 0L

    /** The input buffer the sink has taken only part of, already cut, and the timestamp it was handed with. */
    private var started: ByteBuffer? = null
    private var startedTimeUs = 0L

    override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
        super.configure(audioSinkConfig)
        val format = audioSinkConfig.format
        val next = format.takeIf { it.sampleMimeType == MimeTypes.AUDIO_RAW }
            ?.let { PcmLayout(it.pcmEncoding, it.channelCount, it.sampleRate) }
        if (next != layout) {
            layout = next
            silenceChunk = null
        }
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        val pcm = layout ?: return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        if (buffer !== started) {
            if (!handOverSilence(pcm, presentationTimeUs)) return false
            val leftOutUs = leaveOut(pcm, buffer)
            if (!buffer.hasRemaining()) return true
            started = buffer
            startedTimeUs = presentationTimeUs + leftOutUs + appliedUs
        }
        val taken = super.handleBuffer(buffer, startedTimeUs, encodedAccessUnitCount)
        if (taken) started = null
        return taken
    }

    /** Hands the sink the silence a later delay still needs before the buffer at [presentationTimeUs]. */
    private fun handOverSilence(pcm: PcmLayout, presentationTimeUs: Long): Boolean {
        while (true) {
            silence?.let { pending ->
                if (!super.handleBuffer(pending, silenceTimeUs, 1)) return false
                appliedUs += pcm.durationUs(pcm.framesIn(pending.limit()))
                silence = null
            }
            val frames = pcm.framesFor(delays.audioUs - appliedUs)
            if (frames <= 0) return true
            silence = silenceChunk(pcm, minOf(frames, pcm.framesFor(SILENCE_CHUNK_US)))
            silenceTimeUs = presentationTimeUs + appliedUs
        }
    }

    /** Leaves out the start of [buffer] that an earlier delay still needs, and returns how long a start it left out. */
    private fun leaveOut(pcm: PcmLayout, buffer: ByteBuffer): Long {
        val frames = minOf(pcm.framesFor(appliedUs - delays.audioUs), pcm.framesIn(buffer.remaining()))
        if (frames <= 0) return 0L
        buffer.position(buffer.position() + frames.toInt() * pcm.frameSize)
        val leftOutUs = pcm.durationUs(frames)
        appliedUs -= leftOutUs
        return leftOutUs
    }

    private fun silenceChunk(pcm: PcmLayout, frames: Long): ByteBuffer {
        val chunk = silenceChunk
            ?: ByteBuffer.allocateDirect(pcm.framesFor(SILENCE_CHUNK_US).toInt() * pcm.frameSize)
                .order(ByteOrder.LITTLE_ENDIAN)
                .also { chunk ->
                    // Unsigned 8-bit sound is silent at its midpoint; every other encoding is silent at zero.
                    if (pcm.encoding == C.ENCODING_PCM_8BIT) {
                        while (chunk.hasRemaining()) chunk.put(PCM_8BIT_SILENCE)
                    }
                    silenceChunk = chunk
                }
        chunk.clear()
        chunk.limit(frames.toInt() * pcm.frameSize)
        return chunk
    }

    override fun flush() {
        clearMoves()
        super.flush()
    }

    override fun reset() {
        clearMoves()
        super.reset()
    }

    private fun clearMoves() {
        appliedUs = 0L
        silence = null
        started = null
    }

    /**
     * Frame counts round down both ways, so moving the sound never overshoots the delay and a remainder shorter than
     * a frame is left alone.
     */
    private data class PcmLayout(val encoding: Int, val channelCount: Int, val sampleRate: Int) {
        val frameSize = Util.getPcmFrameSize(encoding, channelCount)

        fun framesFor(durationUs: Long): Long = durationUs * sampleRate / C.MICROS_PER_SECOND

        fun framesIn(bytes: Int): Long = (bytes / frameSize).toLong()

        fun durationUs(frames: Long): Long = Util.sampleCountToDurationUs(frames, sampleRate)
    }

    private companion object {
        const val SILENCE_CHUNK_US = 100_000L
        const val PCM_8BIT_SILENCE = 0x80.toByte()
    }
}
