package tachiyomi.source.local.title

import app.katari.localtitle.chapter.chapterPlace
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.file.isAudioFile
import app.katari.localtitle.file.isChapterFile
import app.katari.localtitle.file.isSubtitleFile
import app.katari.localtitle.track.TrackLabel
import app.katari.localtitle.track.VideoTrack
import app.katari.localtitle.track.findTracks
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.PlaybackDescriptor
import eu.kanade.tachiyomi.source.entry.VideoAudioTrack
import eu.kanade.tachiyomi.source.entry.VideoRequest
import eu.kanade.tachiyomi.source.entry.VideoStream
import eu.kanade.tachiyomi.source.entry.VideoStreamType
import eu.kanade.tachiyomi.source.entry.VideoSubtitle
import tachiyomi.i18n.*
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.server.ServerTitleFile
import tachiyomi.source.local.server.ServerTitles

/** Anime and films: each video file is an episode. */
internal class LocalAnime(
    fileSystem: LocalSourceFileSystem,
    server: ServerTitles,
    coverManager: LocalCoverManager,
    detailsReader: LocalTitleDetailsReader,
    localize: (StringResource) -> String,
) : LocalTitles(EntryType.ANIME, fileSystem, server, coverManager, detailsReader, localize) {

    override suspend fun getMedia(chapterUrl: String): EntryMedia? {
        val place = chapterPlace(type, chapterUrl) ?: return null
        // A comic's chapter has the same kind of address, and its title may be named as an anime is
        if (!isChapterFile(type, place.path)) return null
        val path = place.path
        val title = find(place.titleFolder)
        if (title.isNowhere) return null
        val video = title.folder.find(path)
            ?.takeUnless { it.isFolder }
            ?.stored
            ?: throw Exception(localize(MR.strings.local_episode_missing).format(path))

        val details = detailsReader.read(title)
        val listed = details?.chapters?.find { it.file == path }
        val subtitles = tracks(title, details, path, listed?.subtitles, ::isSubtitleFile)
        val audioTracks = tracks(title, details, path, listed?.audio, ::isAudioFile)
        val stream = VideoStream(
            request = VideoRequest(video.file.uri),
            label = localize(MR.strings.local_source),
            type = VideoStreamType.PROGRESSIVE,
            subtitles = subtitles
                // Without a saved choice the player shows the first, and a forced one has only a few lines
                .sortedBy { it.label.isForced }
                .map { track ->
                    VideoSubtitle(
                        request = VideoRequest(track.file.file.uri),
                        label = track.label.name.orEmpty(),
                        language = track.label.language,
                        isForced = track.label.isForced,
                    )
                },
            audioTracks = audioTracks.map { track ->
                VideoAudioTrack(
                    request = VideoRequest(track.file.file.uri),
                    label = track.label.name.orEmpty(),
                    language = track.label.language,
                    type = VideoStreamType.PROGRESSIVE,
                )
            },
        )
        return EntryMedia.Playback(PlaybackDescriptor(streams = listOf(stream)))
    }

    override fun companionsOf(
        path: String,
        listed: LocalTitleDetails.Chapter?,
        files: List<ServerTitleFile>,
    ): Set<String> {
        val videoName = path.substringBeforeLast('.')
        val named = files.map { it.path }
            // Without looking closer at the tracks of every other episode
            .filter { it.startsWith(videoName, ignoreCase = true) && (isSubtitleFile(it) || isAudioFile(it)) }
            .filter { TrackLabel.of(it, path) != null }
        val tracks = listed?.subtitles.orEmpty() + listed?.audio.orEmpty()
        return super.companionsOf(path, listed, files) + named + tracks.map { it.file }
    }

    /**
     * The tracks of the episode at [path] that are here, with those of the files named after it that the title's
     * [details] show beside the [listed] ones; that is null where they list none.
     */
    private fun tracks(
        title: LocalTitle,
        details: LocalTitleDetails?,
        path: String,
        listed: List<LocalTitleDetails.Track>?,
        isTrack: (String) -> Boolean,
    ): List<VideoTrack<StoredTitleFile>> {
        val folder = title.folder.findFolderOf(path)?.stored
        val named = folder?.let { findTracks(it, path.substringAfterLast('/'), isTrack) }.orEmpty()
            .associateBy { path.replaceAfterLast('/', it.file.name, missingDelimiterValue = it.file.name) }
        val shown = (details ?: LocalTitleDetails()).shownBeside(listed?.map { it.file }, named.keys.asSequence())
        return listed?.let { listedTracks(title, it, isTrack) }.orEmpty() + shown.map(named::getValue)
    }

    /** The [tracks] that are here: those only the server has come with the episode's video. */
    private fun listedTracks(
        title: LocalTitle,
        tracks: List<LocalTitleDetails.Track>,
        isTrack: (String) -> Boolean,
    ): List<VideoTrack<StoredTitleFile>> = tracks.mapNotNull { track ->
        detailsReader.findListed(title, track.file) { isTrack(it.name) && !it.isFolder }
            ?.stored
            ?.let { VideoTrack(it, TrackLabel(track.language, track.name)) }
    }
}
