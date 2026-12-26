package tachiyomi.source.local.title

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.PlaybackDescriptor
import eu.kanade.tachiyomi.source.entry.VideoAudioTrack
import eu.kanade.tachiyomi.source.entry.VideoRequest
import eu.kanade.tachiyomi.source.entry.VideoStream
import eu.kanade.tachiyomi.source.entry.VideoStreamType
import eu.kanade.tachiyomi.source.entry.VideoSubtitle
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.i18n.*
import tachiyomi.source.local.details.LocalTitleDetails
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.io.isAudioFile
import tachiyomi.source.local.io.isSubtitleFile
import tachiyomi.source.local.io.isVideoPath

/** Anime and films: each video file is an episode. */
internal class LocalAnime(
    fileSystem: LocalSourceFileSystem,
    coverManager: LocalCoverManager,
    detailsReader: LocalTitleDetailsReader,
    localize: (StringResource) -> String,
) : LocalTitles(fileSystem, coverManager, detailsReader, localize) {
    override val type = EntryType.ANIME

    // Episodes are counted from 1 again in each season, so the numbers alone would take two seasons for copies
    override fun seasonGroup(season: String): String = localize(MR.strings.season_number).format(season)

    override fun getMedia(chapterUrl: String): EntryMedia? {
        val directory = fileSystem.getTitleDirectory(type, chapterUrl.substringBefore('/')) ?: return null
        val path = chapterUrl.substringAfter('/')
        // A comic's chapter has the same kind of address, and its title may be named as an anime is
        if (!isVideoPath(path)) return null
        val video = fileSystem.findFile(directory, path)
            ?.takeIf { !it.isDirectory }
            ?: throw Exception(localize(MR.strings.local_episode_missing).format(path))

        val listed = detailsReader.read(directory)?.chapters?.find { it.file == path }
        val folder = path.substringBeforeLast('/', "").ifEmpty { null }
            ?.let { fileSystem.findFile(directory, it) }
            ?: directory
        val subtitles = listed?.subtitles?.let { listedTracks(directory, it, ::isSubtitleFile) }
            ?: findTracks(folder, video, ::isSubtitleFile)
        val audioTracks = listed?.audio?.let { listedTracks(directory, it, ::isAudioFile) }
            ?: findTracks(folder, video, ::isAudioFile)
        val stream = VideoStream(
            request = VideoRequest(video.uri),
            label = localize(MR.strings.local_source),
            type = VideoStreamType.PROGRESSIVE,
            subtitles = subtitles
                // Without a saved choice the player shows the first, and a forced one has only a few lines
                .sortedBy(LocalTrackFile::isForced)
                .map { track ->
                    VideoSubtitle(
                        request = VideoRequest(track.file.uri),
                        label = track.name.orEmpty(),
                        language = track.language,
                        isForced = track.isForced,
                    )
                },
            audioTracks = audioTracks.map { track ->
                VideoAudioTrack(
                    request = VideoRequest(track.file.uri),
                    label = track.name.orEmpty(),
                    language = track.language,
                    type = VideoStreamType.PROGRESSIVE,
                )
            },
        )
        return EntryMedia.Playback(PlaybackDescriptor(streams = listOf(stream)))
    }

    private fun listedTracks(
        directory: StorageFile,
        tracks: List<LocalTitleDetails.Track>,
        isTrack: (StorageFile) -> Boolean,
    ): List<LocalTrackFile> = tracks.mapNotNull { track ->
        detailsReader.findListed(directory, track.file) {
            !it.isDirectory && isTrack(it)
        }?.let { LocalTrackFile(it, track.language, track.name) }
    }
}
