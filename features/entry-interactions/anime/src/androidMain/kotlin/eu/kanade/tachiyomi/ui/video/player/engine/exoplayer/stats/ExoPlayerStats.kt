package eu.kanade.tachiyomi.ui.video.player.engine.exoplayer.stats

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaLibraryInfo
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.dash.manifest.DashManifest
import androidx.media3.exoplayer.hls.HlsManifest
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import app.katari.video.engine.spi.stats.DecoderStats
import app.katari.video.engine.spi.stats.HdrFormat
import app.katari.video.engine.spi.stats.PictureStats
import app.katari.video.engine.spi.stats.PlaybackStats
import app.katari.video.engine.spi.stats.SoundStats

/**
 * [player]'s figures of what it plays. It says most of them when asked; the decoder and the measured connection only as
 * they change, so those are listened for from the start. Released with the player.
 */
@OptIn(markerClass = [UnstableApi::class])
internal class ExoPlayerStats(private val player: ExoPlayer) {
    private var decoder: String? = null
    private var connectionBitrate: Long? = null

    init {
        player.addAnalyticsListener(
            object : AnalyticsListener {
                override fun onVideoDecoderInitialized(
                    eventTime: AnalyticsListener.EventTime,
                    decoderName: String,
                    initializedTimestampMs: Long,
                    initializationDurationMs: Long,
                ) {
                    decoder = decoderName
                }

                override fun onVideoDecoderReleased(eventTime: AnalyticsListener.EventTime, decoderName: String) {
                    if (decoder == decoderName) decoder = null
                }

                override fun onBandwidthEstimate(
                    eventTime: AnalyticsListener.EventTime,
                    totalLoadTimeMs: Int,
                    totalBytesLoaded: Long,
                    bitrateEstimate: Long,
                ) {
                    connectionBitrate = bitrateEstimate
                }
            },
        )
    }

    val droppedFrames: Long
        get() = player.videoDecoderCounters?.droppedBufferCount?.toLong() ?: 0L

    fun read(): PlaybackStats {
        val video = player.videoFormat
        return PlaybackStats(
            engine = "ExoPlayer ${MediaLibraryInfo.VERSION}",
            container = container(video),
            picture = video?.pictureStats(),
            decoder = decoder?.let { DecoderStats(name = it, hardware = isHardware(it, video?.sampleMimeType)) },
            sound = player.audioFormat?.let { audio ->
                SoundStats(
                    mimeType = audio.sampleMimeType,
                    sampleRate = audio.sampleRate.known(),
                    channelCount = audio.channelCount.known(),
                )
            },
            pictureBitrate = video?.bitrate?.known()?.toLong(),
            connectionBitrate = connectionBitrate,
        )
    }

    private fun container(video: Format?): String? = when (player.currentManifest) {
        is HlsManifest -> "HLS"
        is DashManifest -> "DASH"
        else -> when (val type = video?.containerMimeType) {
            null -> null
            MimeTypes.VIDEO_MATROSKA -> "Matroska"
            MimeTypes.VIDEO_MP2T -> "MPEG-TS"
            MimeTypes.VIDEO_WEBM -> "WebM"
            else -> type.substringAfter('/').removePrefix("x-").uppercase()
        }
    }
}

private fun Format.pictureStats(): PictureStats? {
    return PictureStats(
        width = width.known() ?: return null,
        height = height.known() ?: return null,
        frameRate = frameRate.takeIf { it > 0f }?.toDouble(),
        mimeType = sampleMimeType,
        profile = codecs?.let(::codecProfileName),
        bitDepth = colorInfo?.lumaBitdepth?.known(),
        hdr = when (colorInfo?.colorTransfer) {
            C.COLOR_TRANSFER_ST2084 -> HdrFormat.Hdr10
            C.COLOR_TRANSFER_HLG -> HdrFormat.Hlg
            else -> null
        },
    )
}

private fun isHardware(decoder: String, mimeType: String?): Boolean? {
    mimeType ?: return null
    val decoders = try {
        MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, false, false)
    } catch (_: MediaCodecUtil.DecoderQueryException) {
        return null
    }
    return decoders.firstOrNull { it.name == decoder }?.hardwareAccelerated
}

private fun Int.known(): Int? = takeIf { it != Format.NO_VALUE }
