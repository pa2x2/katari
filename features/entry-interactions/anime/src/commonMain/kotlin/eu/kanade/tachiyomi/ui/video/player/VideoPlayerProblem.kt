package eu.kanade.tachiyomi.ui.video.player

import app.katari.core.platform.network.ConnectionProblem
import app.katari.core.platform.network.ownConnectionProblem
import app.katari.entry.interactions.viewer.missingsource.ViewedMissingSource
import app.katari.video.engine.spi.player.VideoPlayerError
import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.source.service.SourceFix
import tachiyomi.i18n.*

/**
 * Why an episode couldn't open or stopped playing, grouped by what the viewer can do about it. [details] keeps the
 * technical text, such as the exception or the player's error code, for a bug report.
 */
internal data class VideoPlayerProblem(
    val cause: Cause,
    val details: String? = null,
    /** What the source needs of the person first, such as signing in, which the screens offer ahead of a retry. */
    val fix: SourceFix? = null,
    /** The episode's source under [Cause.SourceMissing], which the screens offer to bring back. */
    val missingSource: ViewedMissingSource? = null,
    /** What the source says about the failure in words meant for the viewer, shown in place of the cause's own. */
    val sourceMessage: String? = null,
    val explanation: StringResource = cause.explanation,
) {
    /**
     * [offersWebView] is false where the source's page can't help: no connection, no extension to ask, or a torrent the
     * source answered with on purpose. [switchHelps] marks the causes another server, dub, quality or stream may avoid,
     * whose screens then point at that choice instead of [explanation].
     */
    enum class Cause(
        val title: StringResource,
        val explanation: StringResource,
        val offersWebView: Boolean = true,
        val switchHelps: Boolean = false,
    ) {
        Offline(MR.strings.exception_offline, MR.strings.anime_problem_offline_explanation, offersWebView = false),
        Unreachable(MR.strings.anime_problem_unreachable, MR.strings.anime_problem_unreachable_explanation),
        TimedOut(
            MR.strings.exception_source_timed_out,
            MR.strings.anime_problem_timed_out_explanation,
            switchHelps = true,
        ),
        SourceFailed(MR.strings.anime_problem_source_failed, MR.strings.anime_problem_source_failed_explanation),
        StreamRejected(MR.strings.anime_problem_stream_rejected, MR.strings.anime_problem_stream_rejected_explanation),
        NoStreams(
            MR.strings.anime_problem_no_streams,
            MR.strings.anime_problem_no_streams_explanation,
            switchHelps = true,
        ),
        TorrentOnly(
            MR.strings.anime_problem_torrent_only,
            MR.strings.anime_problem_torrent_only_explanation,
            offersWebView = false,
            switchHelps = true,
        ),
        Unplayable(
            MR.strings.anime_problem_unplayable,
            MR.strings.anime_problem_unplayable_explanation,
            switchHelps = true,
        ),
        NotDownloaded(
            MR.strings.anime_problem_not_downloaded,
            MR.strings.local_file_not_here,
            offersWebView = false,
        ),
        NotFound(MR.strings.episode_not_found, MR.strings.anime_problem_not_found_explanation),
        NotOffered(
            MR.strings.not_offered_for_episode,
            MR.strings.anime_problem_not_offered_explanation,
            switchHelps = true,
        ),
        SourceMissing(
            MR.strings.source_missing,
            MR.strings.anime_problem_source_missing_explanation,
            offersWebView = false,
        ),
        Stopped(MR.strings.anime_problem_stopped, MR.strings.anime_problem_stopped_explanation, switchHelps = true),
    }
}

internal fun ResolveVideoStream.Reason.toProblem(): VideoPlayerProblem = when (this) {
    ResolveVideoStream.Reason.VideoNotFound,
    ResolveVideoStream.Reason.EpisodeNotFound,
    ResolveVideoStream.Reason.EpisodeMismatch,
    -> VideoPlayerProblem(VideoPlayerProblem.Cause.NotFound)
    ResolveVideoStream.Reason.SourceLoadTimeout,
    ResolveVideoStream.Reason.StreamFetchTimeout,
    -> VideoPlayerProblem(VideoPlayerProblem.Cause.TimedOut)
    ResolveVideoStream.Reason.SourceNotFound -> VideoPlayerProblem(VideoPlayerProblem.Cause.SourceMissing)
    ResolveVideoStream.Reason.NoStreams -> VideoPlayerProblem(VideoPlayerProblem.Cause.NoStreams)
    ResolveVideoStream.Reason.TorrentOnly -> VideoPlayerProblem(VideoPlayerProblem.Cause.TorrentOnly)
    ResolveVideoStream.Reason.OfflineNoDownload -> VideoPlayerProblem(VideoPlayerProblem.Cause.Offline)
    ResolveVideoStream.Reason.PickNotOffered -> VideoPlayerProblem(VideoPlayerProblem.Cause.NotOffered)
    is ResolveVideoStream.Reason.FileNotHere ->
        VideoPlayerProblem(VideoPlayerProblem.Cause.NotDownloaded, explanation = explanation)
    is ResolveVideoStream.Reason.StreamFetchFailed -> VideoPlayerProblem(
        cause = generateSequence(cause) { it.cause }.firstNotNullOfOrNull(::networkCause)
            ?: VideoPlayerProblem.Cause.SourceFailed,
        details = cause.describe(),
    )
}

internal fun VideoPlayerError.toProblem(): VideoPlayerProblem = VideoPlayerProblem(
    cause = when (category) {
        VideoPlayerError.Category.ConnectionFailed -> VideoPlayerProblem.Cause.Unreachable
        VideoPlayerError.Category.ConnectionTimedOut -> VideoPlayerProblem.Cause.TimedOut
        VideoPlayerError.Category.Rejected -> VideoPlayerProblem.Cause.StreamRejected
        VideoPlayerError.Category.Unplayable -> VideoPlayerProblem.Cause.Unplayable
        VideoPlayerError.Category.LoadFailed,
        VideoPlayerError.Category.Other,
        -> VideoPlayerProblem.Cause.Stopped
    },
    details = buildList {
        add(codeName)
        message?.takeIf { it.isNotBlank() }?.let(::add)
        generateSequence(cause) { it.cause }.forEach { add(it.describe()) }
    }.distinct().joinToString(separator = "\n"),
)

private fun networkCause(error: Throwable): VideoPlayerProblem.Cause? = when (error.ownConnectionProblem()) {
    ConnectionProblem.Offline -> VideoPlayerProblem.Cause.Offline
    is ConnectionProblem.Unreachable -> VideoPlayerProblem.Cause.Unreachable
    ConnectionProblem.TimedOut -> VideoPlayerProblem.Cause.TimedOut
    null -> null
}

private fun Throwable.describe(): String =
    listOfNotNull(this::class.qualifiedName ?: this::class.simpleName, message?.takeIf { it.isNotBlank() })
        .joinToString(": ")
