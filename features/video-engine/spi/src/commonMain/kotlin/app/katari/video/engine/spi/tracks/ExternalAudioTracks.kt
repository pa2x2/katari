package app.katari.video.engine.spi.tracks

import eu.kanade.tachiyomi.source.entry.VideoAudioTrack

/** The key an external audio track is chosen and downloaded by. */
fun audioChoiceKey(track: VideoAudioTrack): String {
    return track.key.ifBlank {
        listOf(track.label, track.language, track.request.url).joinToString("|")
    }
}

/**
 * The position among the stream's external audio tracks of the one a playing track comes from. An engine publishes the tracks it loads for a stream's audio
 * tracks with a [VideoTrack.id] of `<n>:…`, n counting them from 1 in order: the form ExoPlayer's merging media
 * source gives the n-th source merged after the stream, whose own tracks are `0:…`.
 */
fun externalAudioPosition(trackId: String?): Int? =
    trackId?.substringBefore(':', missingDelimiterValue = "")?.toIntOrNull()?.minus(1)?.takeIf { it >= 0 }

/** The external audio track a playing track comes from ([externalAudioPosition]). */
fun externalAudioTrackOf(trackId: String?, audioTracks: List<VideoAudioTrack>): VideoAudioTrack? =
    externalAudioPosition(trackId)?.let(audioTracks::getOrNull)
