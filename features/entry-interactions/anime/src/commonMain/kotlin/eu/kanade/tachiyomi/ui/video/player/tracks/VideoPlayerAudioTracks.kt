package eu.kanade.tachiyomi.ui.video.player.tracks

import app.katari.language.api.name.displayName
import app.katari.language.api.tag.LanguageTag
import app.katari.video.engine.spi.player.VideoPlayer
import app.katari.video.engine.spi.tracks.AudioTrackSelection
import app.katari.video.engine.spi.tracks.TrackKind
import app.katari.video.engine.spi.tracks.VideoTrackGroup
import app.katari.video.engine.spi.tracks.VideoTracks
import app.katari.video.engine.spi.tracks.externalAudioPosition
import app.katari.video.engine.spi.tracks.externalAudioTrackOf
import eu.kanade.tachiyomi.source.entry.VideoAudioTrack

/**
 * An audio track of the playing stream: one carried inside it, such as a language of an HLS playlist, or one of its
 * external audio tracks. A source's dubs are separate streams picked in the Dub row; these switch without reloading.
 * Each option is a whole track group, so the bitrate variants of one language stay adaptive.
 *
 * [key] comes from the track's language and label rather than its position, so a pick finds the same track in the
 * next episode of a source, and in the other engine. [label] is null when the track names neither, and the UI numbers
 * it by [number] instead. [needsMpv] marks a track the playing engine can't decode, which only mpv can play.
 */
internal data class VideoPlayerAudioTrackOption(
    val key: String,
    val label: String?,
    val number: Int,
    val selected: Boolean,
    val needsMpv: Boolean = false,
)

/** [externalAudio] is the playing stream's external audio tracks, which name the tracks the engine loaded for them. */
internal fun VideoTracks.availableAudioTracks(externalAudio: List<VideoAudioTrack>): List<VideoPlayerAudioTrackOption> {
    val seenKeys = mutableMapOf<String, Int>()
    return audioGroups().mapIndexed { index, (_, group) ->
        val groupTrack = group.tracks[group.tracks.indexOfFirst { it.supported }.coerceAtLeast(0)]
        val track = externalAudioTrackOf(groupTrack.id, externalAudio)
            ?.let { groupTrack.copy(label = it.label, language = it.language ?: groupTrack.language) }
            ?: groupTrack
        val language = track.language.known()
        val baseKey = audioTrackKey(track.language, track.label)
        // Groups that name themselves alike still need distinct keys.
        val duplicate = seenKeys.getOrDefault(baseKey, 0)
        seenKeys[baseKey] = duplicate + 1
        VideoPlayerAudioTrackOption(
            key = if (duplicate == 0) baseKey else "$baseKey#$duplicate",
            label = track.label?.takeIf { it.isNotBlank() }
                ?: language?.let(LanguageTag::parse)?.displayName(),
            number = index + 1,
            selected = group.selected,
            needsMpv = !group.supported,
        )
    }
}

private fun audioTrackKey(language: String?, label: String?) = "${language.known().orEmpty()}|${label.orEmpty()}"

private fun String?.known(): String? = this?.takeUnless { it.isBlank() || it.equals("und", ignoreCase = true) }

/**
 * Plays the audio track [key] names. When it is null, or this stream has no such track the player can play, the
 * external track the source marks as default plays, else the stream's own default. An external track is asked for
 * before the player lists it too: it may still be loading, and the player waits only for the one it is asked for.
 */
internal fun VideoPlayer.applyAudioTrack(key: String?, externalAudio: List<VideoAudioTrack>) {
    val tracks = state.value.tracks
    val groups = tracks.audioGroups()
    val listed = groups.associateBy { (_, group) ->
        externalAudioPosition(group.tracks[0].id)?.takeIf(externalAudio.indices::contains)
    }
    val playable = externalAudio.indices.filter { listed[it]?.value?.supported != false }
    val group = key?.let { wanted -> tracks.availableAudioTracks(externalAudio).indexOfFirst { it.key == wanted } }
        ?.let(groups::getOrNull)
        ?.takeIf { it.value.supported }
    val external = when {
        group != null -> externalAudioPosition(group.value.tracks[0].id)?.takeIf(externalAudio.indices::contains)
        else -> playable.firstOrNull {
            it !in listed && externalAudio[it].run { audioTrackKey(language, label) } == key
        }
            // Until the player lists its tracks, the key may still name one of the stream's own.
            ?: playable.firstOrNull { externalAudio[it].isDefault }.takeIf { key == null || groups.isNotEmpty() }
    }
    selectAudio(
        when {
            external != null -> AudioTrackSelection.External(external)
            group != null -> AudioTrackSelection.Group(group.index)
            else -> AudioTrackSelection.Default
        },
    )
}

/** The audio groups with their positions among all of [VideoTracks.groups]. */
private fun VideoTracks.audioGroups(): List<IndexedValue<VideoTrackGroup>> = groups.withIndex().filter { (_, group) ->
    group.kind == TrackKind.Audio && group.tracks.isNotEmpty()
}
