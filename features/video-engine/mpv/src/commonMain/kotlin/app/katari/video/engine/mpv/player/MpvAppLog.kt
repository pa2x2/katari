package app.katari.video.engine.mpv.player

import app.katari.video.engine.mpv.client.MpvLogLevel
import app.katari.video.engine.spi.VideoPlayerRole
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * What the app's log keeps of a player on mpv, so a playback problem a viewer reports can be traced afterwards: mpv's
 * warnings and errors, such as a stream whose timestamps jump; the decoder each file plays with, which tells a broken
 * picture from the hardware decoder apart from the stream's own; and the seeks asked of it, which the proxy's dropped
 * connections follow. The seek preview's decoder and seeks aren't kept: its picture isn't what a viewer reports, and it
 * seeks on every move of the timeline.
 */
internal class MpvAppLog(private val role: VideoPlayerRole) {
    val player: String = when (role) {
        is VideoPlayerRole.Watched -> "watched"
        VideoPlayerRole.SeekPreview -> "seek preview"
        VideoPlayerRole.Feed -> "feed"
        VideoPlayerRole.Music -> "music"
    }

    fun add(prefix: String, level: MpvLogLevel, text: String) {
        val priority = when (level) {
            MpvLogLevel.Fatal, MpvLogLevel.Error -> LogPriority.ERROR
            MpvLogLevel.Warn -> LogPriority.WARN
            else -> return
        }
        logcat(priority) { "mpv ($player): ${mpvLogLine(prefix, text)}" }
    }

    /** [hwdec] is mpv's `hwdec-current`: the hardware decoding method, or `no` for software. */
    fun decoding(hwdec: String) {
        if (role == VideoPlayerRole.SeekPreview) return
        val decoder = if (hwdec == "no") "software" else "hardware ($hwdec)"
        logcat(LogPriority.INFO) { "mpv ($player): decodes video in $decoder" }
    }

    fun seekAsked(seconds: String) {
        if (role == VideoPlayerRole.SeekPreview) return
        logcat(LogPriority.INFO) { "mpv ($player): seek to $seconds s" }
    }
}
