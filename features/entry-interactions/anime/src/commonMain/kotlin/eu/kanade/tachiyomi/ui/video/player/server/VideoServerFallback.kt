package eu.kanade.tachiyomi.ui.video.player.server

import app.katari.video.engine.spi.player.VideoPlayerError
import eu.kanade.tachiyomi.source.entry.PlaybackDescriptor
import eu.kanade.tachiyomi.source.entry.PlaybackSelection
import eu.kanade.tachiyomi.source.entry.VideoPlaybackOption
import eu.kanade.tachiyomi.source.media.copy
import eu.kanade.tachiyomi.ui.video.player.ResolveVideoStream
import eu.kanade.tachiyomi.ui.video.player.engine.EngineFailureOutcome
import eu.kanade.tachiyomi.ui.video.player.engine.EngineProblem

/*
 * Automatic server fallback while an episode opens. When the server it opens on fails before the first frame for a
 * reason another server could avoid (the source or the network, not decoding), the player moves on to the next server
 * the source lists. Each server is tried once, at most MAX_SERVER_ATTEMPTS per episode, and never after the viewer
 * picked a server: then the failure is theirs to see, with "Try another server" on the problem screen.
 */

internal data class ServerFallback(
    val tried: Set<String> = emptySet(),
    val explicitPick: Boolean = false,
) {
    /** The server after [failed] in the source's order that hasn't been tried, with [failed] marked as tried. */
    fun next(servers: List<VideoPlaybackOption>, failed: VideoPlaybackOption): Step? {
        if (explicitPick) return null
        val tried = tried + failed.key
        if (tried.size >= MAX_SERVER_ATTEMPTS) return null
        val start = servers.indexOfFirst { it.key == failed.key } + 1
        val next = (servers.drop(start) + servers.take(start)).firstOrNull { it.key !in tried } ?: return null
        return Step(
            fallback = ServerFallback(tried),
            failed = failed,
            next = next,
            attempt = tried.size + 1,
            attempts = minOf(servers.size, MAX_SERVER_ATTEMPTS),
        )
    }

    /** [next] is the [attempt]th server of the [attempts] this episode may try, counting from 1. */
    data class Step(
        val fallback: ServerFallback,
        val failed: VideoPlaybackOption,
        val next: VideoPlaybackOption,
        val attempt: Int,
        val attempts: Int,
    )
}

/** The server [playbackData] played from: the selected one, else the first, which sources play by default. */
internal fun playingServer(playbackData: PlaybackDescriptor): VideoPlaybackOption? {
    return playbackData.servers.firstOrNull { it.key == playbackData.selection.serverKey }
        ?: playbackData.servers.firstOrNull()
}

/**
 * [this] failure with the servers [listedBefore] named for the same dub, when the source failed before listing
 * [selection]'s own. Sources such as Movy list each server on its own, so a server that doesn't answer lists nothing,
 * yet the servers listed before still stand: fallback goes on from them and the problem screen offers them. Streams
 * and qualities were another server's and are left out.
 */
internal fun ResolveVideoStream.Result.Error.withServersListedBefore(
    listedBefore: PlaybackDescriptor?,
    selection: PlaybackSelection?,
): ResolveVideoStream.Result.Error {
    if (playbackData != null || listedBefore == null || selection == null || !reason.allowsServerFallback) return this
    if (selection.dubKey != listedBefore.selection.dubKey) return this
    return copy(
        playbackData = listedBefore.copy(
            selection = selection.copy(streamKey = null),
            sourceQualities = emptyList(),
            streams = emptyList(),
        ),
    )
}

/**
 * Whether another server could avoid [this]: the source or the network failed, or listed nothing Katari can play.
 */
internal val ResolveVideoStream.Reason.allowsServerFallback: Boolean
    get() = this is ResolveVideoStream.Reason.StreamFetchFailed ||
        this == ResolveVideoStream.Reason.StreamFetchTimeout ||
        this == ResolveVideoStream.Reason.NoStreams ||
        this == ResolveVideoStream.Reason.TorrentOnly

/**
 * Whether a player that failed before its first frame on an error of [category] should move to another server: the
 * stream couldn't be loaded, or neither engine could decode it.
 */
internal fun EngineFailureOutcome.allowsServerFallback(category: VideoPlayerError.Category): Boolean = when (this) {
    is EngineFailureOutcome.Switch -> false
    is EngineFailureOutcome.Show -> when (problem) {
        is EngineProblem.Playback -> category in LOAD_FAILURES
        is EngineProblem.BothFailed -> true
        is EngineProblem.OverrideFailed, is EngineProblem.NeedsAddon -> false
    }
}

/** What the player says after moving to another server by itself; [attempt] of [attempts] as in [ServerFallback.Step]. */
internal data class ServerFallbackNotice(
    val failedServer: String,
    val playingServer: String,
    val attempt: Int,
    val attempts: Int,
)

private const val MAX_SERVER_ATTEMPTS = 3
private val LOAD_FAILURES = setOf(
    VideoPlayerError.Category.ConnectionFailed,
    VideoPlayerError.Category.ConnectionTimedOut,
    VideoPlayerError.Category.Rejected,
    VideoPlayerError.Category.LoadFailed,
)
