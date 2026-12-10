package eu.kanade.tachiyomi.ui.video.player.engine.exoplayer

import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.mediacodec.MediaCodecDecoderException
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Which of Android's decoders one player's renderers use, of those [listedDecoders] gives. A decoder that fails to
 * open hands over to the next one Android lists, often a software one. One that fails partway through is passed over
 * for the rest of the player's life, so the player, prepared again, goes on where it stopped with the next one; once
 * none is left, the track counts as one the player can't decode.
 */
@OptIn(markerClass = [UnstableApi::class])
internal class ExoPlayerDecoders(hardware: Boolean) {
    private val listed = listedDecoders(hardware)

    // Renderers read it on the playback thread.
    private val failed = CopyOnWriteArraySet<String>()

    private val selector = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
        listed.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
            .filterNot { it.name in failed }
    }

    fun applyTo(renderers: DefaultRenderersFactory) {
        renderers.setEnableDecoderFallback(true)
        renderers.setMediaCodecSelector(selector)
    }

    /**
     * Passes over the decoder [error] says failed partway through, and returns its name; null when the error is
     * another kind, or that decoder was already passed over.
     */
    fun passOver(error: PlaybackException): String? {
        if (error.errorCode != PlaybackException.ERROR_CODE_DECODING_FAILED) return null
        val decoder = (error.cause as? MediaCodecDecoderException)?.codecInfo?.name ?: return null
        return decoder.takeIf(failed::add)
    }
}

/** With [hardware] off, video decodes only in software, and a video format no software decoder plays has none. */
@OptIn(markerClass = [UnstableApi::class])
internal fun listedDecoders(hardware: Boolean): MediaCodecSelector =
    if (hardware) MediaCodecSelector.DEFAULT else softwareVideoDecoders

@OptIn(markerClass = [UnstableApi::class])
private val softwareVideoDecoders = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
    val decoders = MediaCodecSelector.DEFAULT.getDecoderInfos(
        mimeType,
        requiresSecureDecoder,
        requiresTunnelingDecoder,
    )
    if (MimeTypes.isVideo(mimeType)) decoders.filter { it.softwareOnly } else decoders
}
