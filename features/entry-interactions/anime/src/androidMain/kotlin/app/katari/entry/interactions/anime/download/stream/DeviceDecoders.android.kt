package app.katari.entry.interactions.anime.download.stream

import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import eu.kanade.tachiyomi.ui.video.player.engine.exoplayer.listedDecoders

@OptIn(markerClass = [UnstableApi::class])
internal actual fun isDecodableOnDevice(codecs: String?, hardwareDecoding: Boolean): Boolean {
    val decoders = listedDecoders(hardwareDecoding)
    return codecs.orEmpty().split(',').map(String::trim).filter(String::isNotEmpty).all { codec ->
        val mimeType = MimeTypes.getMediaMimeType(codec) ?: return@all true
        if (!MimeTypes.isVideo(mimeType) && !MimeTypes.isAudio(mimeType)) return@all true
        try {
            decoders.getDecoderInfos(mimeType, false, false).isNotEmpty()
        } catch (_: MediaCodecUtil.DecoderQueryException) {
            true
        }
    }
}
