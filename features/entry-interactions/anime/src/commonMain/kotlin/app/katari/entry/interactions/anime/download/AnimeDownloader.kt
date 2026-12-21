package app.katari.entry.interactions.anime.download

import app.katari.entry.interactions.anime.download.model.AnimeDownload
import app.katari.entry.interactions.anime.download.model.AnimeDownloadFailure
import app.katari.entry.interactions.anime.download.model.AnimeDownloadManifest
import app.katari.entry.interactions.anime.download.model.DownloadedAudioTrack
import app.katari.entry.interactions.anime.download.model.DownloadedSubtitle
import app.katari.entry.interactions.anime.download.model.DownloadedVideo
import app.katari.entry.interactions.anime.download.staging.StagingFolder
import app.katari.entry.interactions.anime.download.stream.UndownloadableStreamException
import app.katari.entry.interactions.anime.download.stream.VideoDownloadProgressTracker
import app.katari.entry.interactions.anime.download.stream.WholeFileTransfer
import app.katari.entry.interactions.anime.download.stream.createFileTransferClient
import app.katari.entry.interactions.anime.download.stream.dash.DashDownload
import app.katari.entry.interactions.anime.download.stream.hls.HlsDownload
import app.katari.entry.interactions.anime.download.stream.mediaFileExtension
import app.katari.entry.interactions.anime.stream.OFF_SUBTITLE_KEY
import app.katari.entry.interactions.anime.stream.PreferredHeight
import app.katari.entry.interactions.anime.stream.StreamTypeProbe
import app.katari.entry.interactions.anime.stream.TorrentStreamException
import app.katari.entry.interactions.anime.stream.automaticSubtitle
import app.katari.entry.interactions.anime.stream.declaredStreamType
import app.katari.entry.interactions.anime.stream.firstPlayableStream
import app.katari.entry.interactions.anime.stream.isTorrent
import app.katari.entry.interactions.anime.stream.pickPreferredSourceQuality
import app.katari.entry.interactions.anime.stream.playableCandidates
import app.katari.entry.interactions.anime.stream.rankStreams
import app.katari.entry.interactions.anime.stream.resolveDeferredStream
import app.katari.entry.interactions.anime.stream.retryingOnReplacement
import app.katari.entry.interactions.anime.stream.savedSubtitle
import app.katari.entry.interactions.anime.stream.streamChoiceKey
import app.katari.entry.interactions.anime.stream.streamDisplayLabel
import app.katari.video.engine.spi.loading.resolvedRequest
import app.katari.video.engine.spi.tracks.audioChoiceKey
import app.katari.video.engine.spi.tracks.subtitleChoiceKey
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.PlaybackSelection
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import eu.kanade.tachiyomi.source.entry.VideoAudioTrack
import eu.kanade.tachiyomi.source.entry.VideoRequest
import eu.kanade.tachiyomi.source.entry.VideoStream
import eu.kanade.tachiyomi.source.entry.VideoStreamType
import eu.kanade.tachiyomi.source.entry.VideoSubtitle
import eu.kanade.tachiyomi.source.media.copy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import logcat.LogPriority
import tachiyomi.core.common.preference.SourcePreferenceProfile
import tachiyomi.core.common.storage.StorageFileResolver
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.adapter.toSEntryChapter
import tachiyomi.domain.entry.model.DownloadPreferences
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.VideoDownloadQualityMode
import tachiyomi.domain.entry.repository.PlaybackPreferencesRepository
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.source.service.awaitInitialized
import java.io.IOException

internal class AnimeDownloader(
    files: StorageFileResolver,
    private val provider: AnimeDownloadProvider,
    private val cache: AnimeDownloadCache,
    private val sourceManager: SourceManager,
    private val playbackPreferencesRepository: PlaybackPreferencesRepository,
    private val networkHelper: NetworkHelper,
    private val streamTypeProbe: StreamTypeProbe,
    private val json: Json,
    hardwareDecoding: () -> Boolean,
) {

    private val fileTransferClient = createFileTransferClient(networkHelper.client)
    private val hlsDownload = HlsDownload(fileTransferClient, hardwareDecoding)
    private val dashDownload = DashDownload(fileTransferClient, hardwareDecoding)
    private val wholeFileTransfer = WholeFileTransfer(files, fileTransferClient)

    // Extensions read logins and API keys from the entry's profile's source preferences, not the active profile's.
    suspend fun download(download: AnimeDownload): AnimeDownloadFailure? =
        withContext(SourcePreferenceProfile.of(download.anime.profileId)) { downloadInProfile(download) }

    private suspend fun downloadInProfile(download: AnimeDownload): AnimeDownloadFailure? {
        // The restored queue resumes as the process starts, before the sources have loaded
        sourceManager.awaitInitialized()
        val source = sourceManager.get(download.anime.source)
            ?: return AnimeDownloadFailure(AnimeDownloadFailure.Reason.SOURCE_NOT_FOUND)
        return sourceManager.retryingOnReplacement(source, failed = { it != null }) { asked ->
            downloadFrom(asked, download)
        }
    }

    private suspend fun downloadFrom(source: UnifiedSource, download: AnimeDownload): AnimeDownloadFailure? {
        val selectedDubKey = download.preferences.dubKey
        val requestedSelection = PlaybackSelection(
            dubKey = selectedDubKey,
            serverKey = download.preferences.serverKey,
            streamKey = download.preferences.streamKey,
        )

        var playbackData = runCatching {
            val media = source.getMedia(download.episode.toSEntryChapter(), requestedSelection)
            (media as? EntryMedia.Playback)?.descriptor
        }.getOrElse {
            return AnimeDownloadFailure(
                reason = AnimeDownloadFailure.Reason.NETWORK,
                message = it.message,
            )
        } ?: return AnimeDownloadFailure(AnimeDownloadFailure.Reason.STREAM_NOT_AVAILABLE)

        if (download.preferences.streamKey == null) {
            val selectedSourceQualityKey = pickPreferredSourceQuality(
                options = playbackData.sourceQualities,
                preferred = download.preferences.qualityMode.preferredHeight,
            )
            if (
                selectedSourceQualityKey != null &&
                selectedSourceQualityKey != playbackData.selection.sourceQualityKey
            ) {
                playbackData = runCatching {
                    val media = source.getMedia(
                        download.episode.toSEntryChapter(),
                        playbackData.selection.copy(sourceQualityKey = selectedSourceQualityKey),
                    )
                    (media as? EntryMedia.Playback)?.descriptor
                }.getOrElse {
                    return AnimeDownloadFailure(
                        reason = AnimeDownloadFailure.Reason.NETWORK,
                        message = it.message,
                    )
                } ?: return AnimeDownloadFailure(AnimeDownloadFailure.Reason.STREAM_NOT_AVAILABLE)
            }
        }

        if (selectedDubKey != null && playbackData.selection.dubKey != selectedDubKey) {
            return AnimeDownloadFailure(AnimeDownloadFailure.Reason.DUB_NOT_AVAILABLE)
        }

        val rankedStreams = rankDownloadStreams(
            preferences = download.preferences,
            streams = playableCandidates(source, playbackData.streams),
            sourceKey = playbackData.selection.streamKey,
        )
        if (rankedStreams.isEmpty()) {
            val reason = if (playbackData.streams.any { it.isTorrent }) {
                AnimeDownloadFailure.Reason.TORRENT_ONLY
            } else {
                AnimeDownloadFailure.Reason.STREAM_NOT_AVAILABLE
            }
            return AnimeDownloadFailure(reason)
        }
        val sourceEpisode = download.episode.toSEntryChapter()
        // Resolved just before downloading, since resolved links expire.
        val stream = firstPlayableStream(rankedStreams, explicitPick = download.preferences.streamKey != null) {
            streamTypeProbe.typed(if (it.request == null) resolveDeferredStream(source, sourceEpisode, it) else it)
        }.getOrElse {
            if (it is TorrentStreamException) {
                return AnimeDownloadFailure(AnimeDownloadFailure.Reason.TORRENT_ONLY)
            }
            return AnimeDownloadFailure(reason = AnimeDownloadFailure.Reason.NETWORK, message = it.message)
        }
        if (stream.type !in DOWNLOADABLE_STREAM_TYPES) {
            return AnimeDownloadFailure(AnimeDownloadFailure.Reason.UNSUPPORTED_STREAM)
        }

        val subtitleCandidates = stream.subtitles.filter { it.request.url.isNotBlank() }
        val subtitles = when (val selectedKey = download.preferences.subtitleKey) {
            null -> automaticSubtitle(
                playbackPreferencesRepository.getByEntryId(download.anime.id)?.subtitleKey,
                subtitleCandidates,
            )
            OFF_SUBTITLE_KEY -> null
            else -> savedSubtitle(selectedKey, subtitleCandidates)
                ?: return AnimeDownloadFailure(AnimeDownloadFailure.Reason.SUBTITLE_NOT_AVAILABLE)
        }.let(::listOfNotNull)
        val audioTrack = selectDownloadAudioTrack(stream.audioTracks, download.preferences.audioKey)

        val animeDir = provider.getAnimeDir(download.anime.downloadFolderTitle, source)
            .getOrElse {
                return AnimeDownloadFailure(
                    reason = AnimeDownloadFailure.Reason.UNKNOWN,
                    message = it.message,
                )
            }
        val episodeDirName = provider.getEpisodeDirName(download.episode.name, download.episode.url)
        // What a failed or interrupted attempt left stays for the next one, which keeps the segments it can.
        val staging = provider.beginEpisodePackage(animeDir, episodeDirName)
            .getOrElse { return AnimeDownloadFailure(AnimeDownloadFailure.Reason.UNKNOWN, it.message) }

        try {
            download.status = AnimeDownload.State.RESOLVING
            download.selection = playbackData.selection.copy(streamKey = streamChoiceKey(stream))
            download.playbackData = playbackData.copy(selection = download.selection)
            download.stream = stream
            download.subtitles = subtitles

            download.status = AnimeDownload.State.DOWNLOADING
            download.progress = 0

            val videoFileName = downloadVideo(download, stream, staging)
            download.progress = maxOf(download.progress, if (subtitles.isEmpty()) 90 else 80)

            val audioFiles = listOfNotNull(
                audioTrack?.let { downloadAudioTrack(it, download.preferences.qualityMode.preferredHeight, staging) },
            )

            val subtitleFiles = subtitles.mapIndexed { index, subtitle ->
                downloadSubtitle(index, subtitle, staging)
            }
            download.progress = 95

            staging.finish()
            writeManifest(download, stream, videoFileName, subtitleFiles, audioFiles, staging)

            val _ = provider.publishEpisodePackage(animeDir, staging.directory, episodeDirName).getOrThrow()
            cache.addEpisode(episodeDirName, animeDir, download.anime)
            download.progress = 100
            download.status = AnimeDownload.State.DOWNLOADED
            return null
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            logcat(LogPriority.ERROR, e) { "Failed to download ${download.anime.title} - ${download.episode.name}" }
            return AnimeDownloadFailure(
                reason = when {
                    e is UndownloadableStreamException -> e.failureReason
                    e is UnsupportedOperationException -> AnimeDownloadFailure.Reason.UNSUPPORTED_STREAM
                    e is IOException -> AnimeDownloadFailure.Reason.NETWORK
                    else -> AnimeDownloadFailure.Reason.UNKNOWN
                },
                message = e.message ?: e::class.simpleName,
            )
        } finally {
            staging.close()
        }
    }

    private suspend fun downloadVideo(download: AnimeDownload, stream: VideoStream, staging: StagingFolder): String {
        val progressTracker = VideoDownloadProgressTracker(download)
        val preferredHeight = download.preferences.qualityMode.preferredHeight
        return when (stream.type) {
            VideoStreamType.PROGRESSIVE -> {
                val extension = mediaFileExtension(stream.resolvedRequest.url, stream.mimeType, fallback = "mp4")
                val fileName = "$VIDEO_FILE_NAME.$extension"
                wholeFileTransfer.copyInto(
                    stream.resolvedRequest,
                    staging.newFile(fileName)::openOutputStream,
                    progressTracker,
                )
                progressTracker.onVideoTransferComplete()
                fileName
            }
            VideoStreamType.HLS -> {
                hlsDownload.download(stream.resolvedRequest, preferredHeight, VIDEO_FILE_NAME, staging, progressTracker)
            }
            VideoStreamType.DASH -> {
                dashDownload.download(stream.resolvedRequest, preferredHeight, staging, progressTracker)
            }
            else -> {
                throw UnsupportedOperationException("Unsupported stream type: ${stream.type}")
            }
        }
    }

    private suspend fun downloadAudioTrack(
        track: VideoAudioTrack,
        preferredHeight: PreferredHeight,
        staging: StagingFolder,
    ): DownloadedAudioTrack {
        if (track.type == VideoStreamType.DASH) throw UnsupportedOperationException("DASH audio track '${track.key}'")
        val isHls = track.type == VideoStreamType.HLS
        val fileName = if (isHls) {
            hlsDownload.download(track.request, preferredHeight, AUDIO_FILE_NAME, staging, progressTracker = null)
        } else {
            val name = "$AUDIO_FILE_NAME.${mediaFileExtension(track.request.url, track.mimeType, fallback = "m4a")}"
            wholeFileTransfer.copyInto(track.request, staging.newFile(name)::openOutputStream)
            name
        }
        return DownloadedAudioTrack(
            key = audioChoiceKey(track),
            label = track.label,
            language = track.language,
            mimeType = track.mimeType,
            streamType = if (isHls) VideoStreamType.HLS else VideoStreamType.PROGRESSIVE,
            fileName = fileName,
            isDefault = track.isDefault,
        )
    }

    private suspend fun downloadSubtitle(
        index: Int,
        subtitle: VideoSubtitle,
        staging: StagingFolder,
    ): DownloadedSubtitle {
        val extension = mediaFileExtension(subtitle.request.url, subtitle.mimeType, fallback = "vtt")
        val fileName = "subtitle_${index + 1}.$extension"
        wholeFileTransfer.copyInto(subtitle.request, staging.newFile(fileName)::openOutputStream)
        return DownloadedSubtitle(
            key = subtitleChoiceKey(subtitle),
            label = subtitle.label,
            language = subtitle.language,
            mimeType = subtitle.mimeType,
            fileName = fileName,
            isDefault = subtitle.isDefault,
            isForced = subtitle.isForced,
        )
    }

    private fun writeManifest(
        download: AnimeDownload,
        stream: VideoStream,
        videoFileName: String,
        subtitleFiles: List<DownloadedSubtitle>,
        audioFiles: List<DownloadedAudioTrack>,
        staging: StagingFolder,
    ) {
        val file = staging.newFile(MANIFEST_FILE_NAME)
        val manifest = AnimeDownloadManifest(
            animeId = download.anime.id,
            episodeId = download.episode.id,
            animeTitle = download.anime.title,
            episodeTitle = download.episode.name,
            originalEpisodeUrl = download.episode.url,
            qualityMode = download.preferences.qualityMode.name,
            selection = download.selection,
            video = DownloadedVideo(
                fileName = videoFileName,
                sourceUrl = stream.resolvedRequest.url,
                headers = stream.resolvedRequest.headers,
                label = streamDisplayLabel(stream),
                streamType = stream.type,
                mimeType = stream.mimeType,
                mpvOptions = stream.mpvOptions,
            ),
            subtitles = subtitleFiles,
            audioTracks = audioFiles,
            markers = stream.markers,
            artifacts = provider.createArtifactRecords(staging.directory),
        )
        file.openOutputStream().use {
            it.write(json.encodeToString(manifest).toByteArray())
        }
    }

    companion object {
        const val MANIFEST_FILE_NAME = "anime_download.json"
        private const val VIDEO_FILE_NAME = "video"

        // Numbered like the subtitle files, though a download keeps one audio track for now.
        private const val AUDIO_FILE_NAME = "audio_1"
        private val DOWNLOADABLE_STREAM_TYPES =
            setOf(VideoStreamType.PROGRESSIVE, VideoStreamType.HLS, VideoStreamType.DASH)
    }
}

private val UndownloadableStreamException.failureReason: AnimeDownloadFailure.Reason
    get() = when (reason) {
        UndownloadableStreamException.Reason.LIVE -> AnimeDownloadFailure.Reason.LIVE_STREAM
        UndownloadableStreamException.Reason.COPY_PROTECTED -> AnimeDownloadFailure.Reason.COPY_PROTECTED
    }

/**
 * The external audio track a download keeps: the one picked in the download options, else the one the source marks
 * as default, else the first. A stream that has external audio may have no audio of its own, so it keeps one.
 */
internal fun selectDownloadAudioTrack(tracks: List<VideoAudioTrack>, audioKey: String?): VideoAudioTrack? {
    return tracks.firstOrNull { audioChoiceKey(it) == audioKey }
        ?: tracks.firstOrNull(VideoAudioTrack::isDefault)
        ?: tracks.firstOrNull()
}

/**
 * The streams a download tries, in order. A stream picked in the download options is the only one; otherwise
 * progressive files come first, since they need no playlist rewriting, and the rest follows the player's order.
 */
internal fun rankDownloadStreams(
    preferences: DownloadPreferences,
    streams: List<VideoStream>,
    sourceKey: String?,
): List<VideoStream> {
    preferences.streamKey?.let { key -> return listOfNotNull(streams.firstOrNull { streamChoiceKey(it) == key }) }
    val progressiveStreams = streams.filter { declaredStreamType(it) == VideoStreamType.PROGRESSIVE }
    return rankStreams(
        streams = progressiveStreams.ifEmpty { streams },
        savedKey = null,
        sourceKey = sourceKey,
        preferredHeight = preferences.qualityMode.preferredHeight,
    )
}

internal val VideoDownloadQualityMode.preferredHeight: PreferredHeight
    get() = when (this) {
        VideoDownloadQualityMode.BEST -> PreferredHeight.Highest
        VideoDownloadQualityMode.DATA_SAVING -> PreferredHeight.Lowest
        VideoDownloadQualityMode.BALANCED -> PreferredHeight.Near(720)
    }
