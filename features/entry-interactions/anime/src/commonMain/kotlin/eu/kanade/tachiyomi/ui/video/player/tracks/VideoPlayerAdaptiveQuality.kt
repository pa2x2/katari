package eu.kanade.tachiyomi.ui.video.player.tracks

import app.katari.entry.interactions.anime.stream.PreferredHeight
import app.katari.entry.interactions.anime.stream.pickByHeight
import app.katari.video.engine.spi.player.VideoPlayer
import app.katari.video.engine.spi.tracks.TrackKind
import app.katari.video.engine.spi.tracks.VideoTrackSelection
import app.katari.video.engine.spi.tracks.VideoTracks
import eu.kanade.tachiyomi.ui.video.player.VideoAdaptiveQualityPreference

/** The heights of the stream's variants the player can play. */
internal fun VideoTracks.variantHeights(): List<Int> = variants().map { it.height }.distinct()

/**
 * Plays the quality [preference] asks for: the variant nearest its height when the stream lists variants, otherwise any
 * variant no taller than it.
 */
internal fun VideoPlayer.applyAdaptiveQuality(preference: VideoAdaptiveQualityPreference) {
    selectVideo(
        when (preference) {
            VideoAdaptiveQualityPreference.Auto -> VideoTrackSelection.Auto
            is VideoAdaptiveQualityPreference.SpecificHeight ->
                state.value.tracks.nearestVariant(preference.height)
                    ?: VideoTrackSelection.MaxHeight(preference.height)
        },
    )
}

private fun VideoTracks.nearestVariant(height: Int): VideoTrackSelection.Variant? =
    pickByHeight(variants(), PreferredHeight.Near(height)) { it.height }?.selection

private class SizedVariant(val height: Int, val selection: VideoTrackSelection.Variant)

private fun VideoTracks.variants(): List<SizedVariant> = groups.withIndex()
    .filter { (_, group) -> group.kind == TrackKind.Video && group.supported }
    .flatMap { (groupIndex, group) ->
        group.tracks.withIndex().filter { (_, track) -> track.supported }.mapNotNull { (trackIndex, track) ->
            track.height?.takeIf { it > 0 }
                ?.let { SizedVariant(it, VideoTrackSelection.Variant(groupIndex, trackIndex)) }
        }
    }
