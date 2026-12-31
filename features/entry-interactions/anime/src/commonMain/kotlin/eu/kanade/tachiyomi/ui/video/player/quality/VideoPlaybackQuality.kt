package eu.kanade.tachiyomi.ui.video.player.quality

import app.katari.entry.interactions.anime.stream.declaredStreamType
import app.katari.entry.interactions.anime.stream.pickByHeight
import app.katari.entry.interactions.anime.stream.rankStreams
import app.katari.entry.interactions.anime.stream.sourceQualityHeight
import app.katari.entry.interactions.anime.stream.streamChoiceKey
import app.katari.entry.interactions.anime.stream.streamHeight
import eu.kanade.tachiyomi.source.entry.PlaybackDescriptor
import eu.kanade.tachiyomi.source.entry.PlaybackSelection
import eu.kanade.tachiyomi.source.entry.VideoStreamType
import eu.kanade.tachiyomi.source.media.copy
import eu.kanade.tachiyomi.ui.video.player.VideoAdaptiveQualityPreference
import eu.kanade.tachiyomi.ui.video.player.VideoPlaybackUiState
import eu.kanade.tachiyomi.ui.video.player.withSelectedSourceQuality
import eu.kanade.tachiyomi.ui.video.player.withSelectedStream
import tachiyomi.domain.entry.model.PreferredHeight
import kotlin.math.abs

/**
 * Every height the site has for what plays, tallest first: the playing stream's own variants, the other streams' and
 * the qualities the source lists apart. A stream of one size goes by the height its listing names, as a film's picture
 * is lower than that; its picture's height counts only while nothing names one.
 */
internal val VideoPlaybackUiState.qualityHeights: List<Int>
    get() {
        val listed = playbackData.streams.mapNotNull(::streamHeight) +
            playbackData.sourceQualities.mapNotNull(::sourceQualityHeight)
        val playing = variantHeights.takeIf { adapts || listed.isEmpty() }.orEmpty()
        return (playing + listed).distinct().sortedDescending()
    }

/** The one of [qualityHeights] the title's quality stands for: a height this episode lacks takes the nearest. */
internal val VideoPlaybackUiState.shownQuality: VideoAdaptiveQualityPreference
    get() = currentAdaptiveQuality.heightOrNull()
        ?.let { height -> pickByHeight(qualityHeights, PreferredHeight.Near(height)) { it } }
        ?.let(VideoAdaptiveQualityPreference::SpecificHeight)
        ?: VideoAdaptiveQualityPreference.Auto

/**
 * The one of [qualityHeights] playing: of a stream with variants, the one its picture, [pictureHeight] tall, comes
 * from; of a stream of one size, the height its listing names.
 */
internal fun VideoPlaybackUiState.playingQuality(pictureHeight: Int?): Int? = when {
    !adapts -> streamHeight(currentStream) ?: pictureHeight
    pictureHeight != null -> variantHeights.minBy { abs(it - pictureHeight) }
    else -> null
}

/** What to ask the source for to play [quality]; null when the playing stream has it already. */
internal fun VideoPlaybackUiState.selectionFor(quality: VideoAdaptiveQualityPreference): PlaybackSelection? {
    val saved = persistedSourceSelection
    val height = quality.heightOrNull()
    if (adapts && (height == null || height in variantHeights)) return null
    if (height == null) {
        if (playbackData.streams.size <= 1 && playbackData.sourceQualities.size <= 1) return null
        val adaptive = playbackData.streams.firstOrNull { stream ->
            streamHeight(stream) == null && declaredStreamType(stream) in ADAPTIVE_TYPES
        }
        return saved.copy(streamKey = adaptive?.let(::streamChoiceKey), sourceQualityKey = null)
    }
    if (streamHeight(currentStream) == height) return null
    val stream = rankStreams(
        streams = playbackData.streams.filter { streamHeight(it) == height },
        savedKey = null,
        sourceKey = null,
        preferredHeight = null,
    ).firstOrNull()
    if (stream != null) return saved.withSelectedStream(streamChoiceKey(stream))
    return playbackData.sourceQualities.firstOrNull { sourceQualityHeight(it) == height }
        ?.let { saved.withSelectedSourceQuality(it.key, saved) }
        ?.takeIf { it != saved }
}

/**
 * The quality the viewer asks for by picking [picked]'s stream or source quality among these options, where [from] had
 * others: Auto for one that names no height, null when they picked neither.
 */
internal fun PlaybackDescriptor.pickedQuality(
    from: PlaybackSelection,
    picked: PlaybackSelection,
): VideoAdaptiveQualityPreference? {
    val height = when {
        picked.streamKey != null && picked.streamKey != from.streamKey ->
            streams.firstOrNull { streamChoiceKey(it) == picked.streamKey }?.let(::streamHeight)
        picked.sourceQualityKey != null && picked.sourceQualityKey != from.sourceQualityKey ->
            sourceQualities.firstOrNull { it.key == picked.sourceQualityKey }?.let(::sourceQualityHeight)
        else -> return null
    }
    return height?.let(VideoAdaptiveQualityPreference::SpecificHeight) ?: VideoAdaptiveQualityPreference.Auto
}

/** The playing stream has variants to move between, so it plays another height without loading anew. */
private val VideoPlaybackUiState.adapts: Boolean get() = variantHeights.size > 1

private val ADAPTIVE_TYPES = setOf(VideoStreamType.HLS, VideoStreamType.DASH)
