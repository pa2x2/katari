package eu.kanade.tachiyomi.source.aniyomi.playback

import eu.kanade.tachiyomi.source.entry.VideoRequest
import eu.kanade.tachiyomi.source.entry.VideoStream
import eu.kanade.tachiyomi.source.media.copy

/** The links of the stream's video, subtitles and audio tracks. */
internal val VideoStream.urls: List<String>
    get() = listOfNotNull(request?.url) + subtitles.map { it.request.url } + audioTracks.map { it.request.url }

/** [this] with every one of its [urls] replaced by what [transform] makes of it. */
internal fun VideoStream.mapUrls(transform: (String) -> String): VideoStream {
    fun VideoRequest.mapped() = copy(url = transform(url))
    return copy(
        request = request?.mapped(),
        subtitles = subtitles.map { it.copy(request = it.request.mapped()) },
        audioTracks = audioTracks.map { it.copy(request = it.request.mapped()) },
    )
}
