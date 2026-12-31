package app.katari.video.engine.mpv.stats

import app.katari.video.engine.mpv.client.MpvClient
import app.katari.video.engine.mpv.tracks.MpvTrack
import app.katari.video.engine.mpv.tracks.MpvTrackKind
import app.katari.video.engine.mpv.tracks.sampleMimeType
import app.katari.video.engine.spi.stats.DecoderStats
import app.katari.video.engine.spi.stats.HdrFormat
import app.katari.video.engine.spi.stats.PictureStats
import app.katari.video.engine.spi.stats.PlaybackStats
import app.katari.video.engine.spi.stats.SoundStats

/**
 * mpv's figures of what it plays now. [connectionBitrate] is the stream proxy's: mpv's own `cache-speed` measures how
 * fast the proxy hands data over, and is 0 for HLS and DASH. On the mpv thread.
 */
internal fun MpvClient.readPlaybackStats(connectionBitrate: Long?): PlaybackStats {
    val video = playingTrack(MpvTrackKind.Video)
    return PlaybackStats(
        engine = engineName(getString("mpv-version")),
        container = getString("file-format")?.let(::containerName),
        picture = video?.let(::pictureStats),
        decoder = video?.decoder?.let(::decoderStats),
        sound = playingTrack(MpvTrackKind.Audio)?.let(::soundStats),
        pictureBitrate = getLong("video-bitrate")?.takeIf { it > 0 },
        connectionBitrate = connectionBitrate,
    )
}

private fun MpvClient.playingTrack(kind: MpvTrackKind): MpvTrack? =
    getString("current-tracks/${kind.mpvName}")?.let(MpvTrack::parse)

private fun MpvClient.pictureStats(track: MpvTrack): PictureStats? {
    val width = getLong("video-params/w")?.toInt() ?: return null
    val height = getLong("video-params/h")?.toInt() ?: return null
    // Frames the graphics chip keeps have its own format, which names the one they were decoded to
    val pixels = getString("video-params/hw-pixelformat") ?: getString("video-params/pixelformat")
    return PictureStats(
        width = width,
        height = height,
        frameRate = getDouble("container-fps")?.takeIf { it > 0 },
        mimeType = sampleMimeType(MpvTrackKind.Video, track.codec),
        profile = track.codecProfile,
        bitDepth = pixels?.let(::bitDepth),
        hdr = when (getString("video-params/gamma")) {
            "pq" -> HdrFormat.Hdr10
            "hlg" -> HdrFormat.Hlg
            else -> null
        },
    )
}

private fun MpvClient.decoderStats(decoder: String): DecoderStats {
    val hardware = getString("hwdec-current")?.takeUnless { it.isEmpty() || it == "no" }
    return DecoderStats(name = hardware ?: decoder, hardware = hardware != null)
}

private fun MpvClient.soundStats(track: MpvTrack) = SoundStats(
    mimeType = sampleMimeType(MpvTrackKind.Audio, track.codec),
    sampleRate = getLong("audio-params/samplerate")?.toInt() ?: track.sampleRate,
    channelCount = getLong("audio-params/channel-count")?.toInt() ?: track.channelCount,
)

/** "mpv v0.42.0-dev-g1a2b3c4" as "mpv 0.42.0". */
private fun engineName(version: String?): String =
    listOfNotNull("mpv", version?.let(VERSION_NUMBER::find)?.value).joinToString(" ")

/** The bits FFmpeg's pixel formats end with, such as yuv420p10le, p010 and nv12's none, which are 8. */
private fun bitDepth(pixelFormat: String): Int =
    HIGH_BIT_DEPTH.find(pixelFormat)?.groupValues?.get(1)?.toInt() ?: STANDARD_BIT_DEPTH

/** mpv names a container by its demuxer, which FFmpeg names after every file extension it opens. */
private fun containerName(demuxer: String): String = when (demuxer) {
    "mkv" -> "Matroska"
    "mov,mp4,m4a,3gp,3g2,mj2" -> "MP4"
    "mpegts" -> "MPEG-TS"
    else -> demuxer.substringBefore(',').uppercase()
}

private val VERSION_NUMBER = Regex("""\d+(\.\d+)+""")
private val HIGH_BIT_DEPTH = Regex("""p0?(1[0-6])""")
private const val STANDARD_BIT_DEPTH = 8
