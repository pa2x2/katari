package app.katari.entry.interactions.anime.stream

import eu.kanade.tachiyomi.source.entry.VideoStream
import eu.kanade.tachiyomi.source.entry.VideoStreamType
import tachiyomi.domain.entry.model.PreferredHeight

/**
 * The key a stream is picked, remembered and downloaded by. Streams without a key or label fall back to their hints,
 * then their URL, so two unlabelled qualities of one server stay apart.
 */
internal fun streamChoiceKey(stream: VideoStream): String {
    return stream.key
        .ifBlank { stream.label }
        .ifBlank { listOfNotNull(stream.height?.let { "${it}p" }, stream.bitrate?.toString()).joinToString("|") }
        .ifBlank { stream.request?.url.orEmpty() }
}

/**
 * [streams] in the order the player and the feed try them: the title's saved stream, then the one the source prefers,
 * then those nearest [preferredHeight], then the rest, best transport first. Later ones are only tried when an earlier
 * one can't be resolved. A height the viewer picked for the title, [pickedHeight], comes before both keys: they lead
 * only while their stream has the height nearest it, or names none and may adapt to it.
 */
internal fun rankStreams(
    streams: List<VideoStream>,
    savedKey: String?,
    sourceKey: String?,
    preferredHeight: PreferredHeight?,
    pickedHeight: PreferredHeight.Near? = null,
): List<VideoStream> {
    val byHeight = (pickedHeight ?: preferredHeight)?.let { rankByHeight(streams, it, ::streamHeight) }.orEmpty()
    val nearestHeight = byHeight.firstOrNull()?.let(::streamHeight)
    val picked = listOfNotNull(savedKey, sourceKey)
        .mapNotNull { key -> streams.firstOrNull { streamChoiceKey(it) == key } }
        .filter { pickedHeight == null || (streamHeight(it) ?: nearestHeight) == nearestHeight }
    return (picked + byHeight + streams.sortedByDescending(::streamScore)).distinct()
}

internal fun streamHeight(stream: VideoStream): Int? = stream.height ?: videoHeightOf(stream.label)

private fun streamScore(stream: VideoStream): Int {
    val typeScore = when (declaredStreamType(stream)) {
        VideoStreamType.HLS -> 400
        VideoStreamType.PROGRESSIVE -> 300
        VideoStreamType.DASH -> 200
        VideoStreamType.UNKNOWN -> 100
    }
    val mimeScore = when {
        stream.mimeType?.contains("mp4", ignoreCase = true) == true -> 30
        stream.mimeType?.contains("mpegurl", ignoreCase = true) == true -> 20
        stream.mimeType?.contains("dash", ignoreCase = true) == true -> 10
        else -> 0
    }
    val headerScore = if (stream.request?.headers.isNullOrEmpty()) 0 else 5
    val labelScore = if (stream.label.isNotBlank()) 1 else 0
    return typeScore + mimeScore + headerScore + labelScore
}
