package eu.kanade.tachiyomi.ui.video.player.engine.exoplayer

import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

/**
 * Which of Android's decoders the player's renderers use. A decoder that fails to open hands over to the next one
 * Android lists, often a software one, rather than failing the stream. With [hardware] off, video decodes only in
 * software, and a video format no software decoder plays counts as one the player can't decode.
 */
@OptIn(markerClass = [UnstableApi::class])
internal fun DefaultRenderersFactory.decoding(hardware: Boolean): DefaultRenderersFactory {
    setEnableDecoderFallback(true)
    if (!hardware) setMediaCodecSelector(softwareVideoDecoders)
    return this
}

@OptIn(markerClass = [UnstableApi::class])
private val softwareVideoDecoders = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
    val decoders = MediaCodecSelector.DEFAULT.getDecoderInfos(
        mimeType,
        requiresSecureDecoder,
        requiresTunnelingDecoder,
    )
    if (MimeTypes.isVideo(mimeType)) decoders.filter { it.softwareOnly } else decoders
}
