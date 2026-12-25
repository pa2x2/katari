package app.katari.entry.interactions.anime.download.quality

import app.katari.entry.interactions.anime.stream.declaredStreamType
import app.katari.entry.interactions.anime.stream.rankByHeight
import app.katari.entry.interactions.anime.stream.rankStreams
import app.katari.entry.interactions.anime.stream.streamChoiceKey
import app.katari.entry.interactions.anime.stream.streamHeight
import eu.kanade.tachiyomi.source.entry.VideoStream
import eu.kanade.tachiyomi.source.entry.VideoStreamType
import tachiyomi.domain.entry.model.PreferredHeight

/**
 * The [streams] a download in [quality] tries, in order: those whose listing names the height nearest it, then the
 * rest. Of one height, progressive files come first, since they need no playlist rewriting, then the source's own pick,
 * [sourceKey], then the player's order.
 */
internal fun rankDownloadStreams(
    streams: List<VideoStream>,
    sourceKey: String?,
    quality: PreferredHeight,
): List<VideoStream> {
    val byTransport = rankStreams(streams, savedKey = null, sourceKey = null, preferredHeight = null)
        .sortedWith(
            compareByDescending<VideoStream> { declaredStreamType(it) == VideoStreamType.PROGRESSIVE }
                .thenByDescending { streamChoiceKey(it) == sourceKey },
        )
    return (rankByHeight(byTransport, quality, ::streamHeight) + byTransport).distinct()
}
