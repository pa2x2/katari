package app.katari.video.engine.mpv

import app.katari.video.engine.mpv.player.DesktopMpvPlatform
import app.katari.video.engine.mpv.player.MpvPlayer
import app.katari.video.engine.mpv.quality.MpvBandwidthMeter
import app.katari.video.engine.mpv.system.mpvSystem
import app.katari.video.engine.spi.VideoEngine
import app.katari.video.engine.spi.VideoPlayerRole
import app.katari.video.engine.spi.client
import app.katari.video.engine.spi.loading.VideoRequestHeaders
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.source.entry.VideoStream
import java.io.File

/**
 * The desktop's one engine: the shared mpv player on the libmpv the app carries ([DesktopMpvPlatform]), drawing
 * into Compose, for every role. The seek preview and the feed's clips measure their own throughput, so their loads
 * never sway the watched player's choice of quality: the feed loads several clips at once, which each see a share of
 * the connection.
 */
class MpvVideoEngine(
    private val networkHelper: NetworkHelper,
    private val hardwareDecoding: () -> Boolean,
    shaderCache: File,
) : VideoEngine {
    override val name: String = "mpv"

    private val platform = DesktopMpvPlatform(shaderCache)
    private val bandwidthMeter = MpvBandwidthMeter()
    private val feedBandwidthMeter = MpvBandwidthMeter()

    override fun createPlayer(stream: VideoStream, role: VideoPlayerRole): VideoPlayer {
        return MpvPlayer(
            platform = platform,
            client = role.client(networkHelper.client),
            stream = stream,
            headers = VideoRequestHeaders(stream, networkHelper::defaultUserAgentProvider),
            role = role,
            bandwidthMeter = when (role) {
                is VideoPlayerRole.Watched -> bandwidthMeter
                VideoPlayerRole.Feed -> feedBandwidthMeter
                VideoPlayerRole.SeekPreview, VideoPlayerRole.Music -> MpvBandwidthMeter()
            },
            hardwareDecoding = hardwareDecoding(),
        )
    }

    companion object {
        /** Finds out whether the GPU can render, which the first player would otherwise wait for as it opens. */
        fun checkGpu() {
            val _ = mpvSystem.rendersOnGpu
        }
    }
}
