package eu.kanade.tachiyomi.ui.video.player

import app.katari.entry.interactions.anime.download.AnimeDownloadCache
import app.katari.entry.interactions.anime.download.model.AnimeDownloadManifest
import app.katari.entry.interactions.anime.download.model.EpisodePackage
import app.katari.entry.interactions.anime.stream.ResolvedStreamCache
import app.katari.entry.interactions.anime.stream.StreamResolveTimeoutException
import app.katari.entry.interactions.anime.stream.StreamTypeProbe
import app.katari.entry.interactions.anime.stream.TorrentStreamException
import app.katari.entry.interactions.anime.stream.awaitReplacement
import app.katari.entry.interactions.anime.stream.firstPlayableStream
import app.katari.entry.interactions.anime.stream.isTorrent
import app.katari.entry.interactions.anime.stream.pickPreferredSourceQuality
import app.katari.entry.interactions.anime.stream.playableCandidates
import app.katari.entry.interactions.anime.stream.rankStreams
import app.katari.entry.interactions.anime.stream.replacements
import app.katari.entry.interactions.anime.stream.resolveDeferredStream
import app.katari.entry.interactions.anime.stream.retryingOnReplacement
import app.katari.entry.interactions.anime.stream.streamChoiceKey
import app.katari.entry.interactions.runtime.usage.waitingOnSource
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.PlaybackDescriptor
import eu.kanade.tachiyomi.source.entry.PlaybackSelection
import eu.kanade.tachiyomi.source.entry.SEntryChapter
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import eu.kanade.tachiyomi.source.entry.VideoAudioTrack
import eu.kanade.tachiyomi.source.entry.VideoRequest
import eu.kanade.tachiyomi.source.entry.VideoStream
import eu.kanade.tachiyomi.source.entry.VideoStreamType
import eu.kanade.tachiyomi.source.entry.VideoSubtitle
import eu.kanade.tachiyomi.source.media.copy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import tachiyomi.core.common.storage.ListedStorageFile
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.adapter.toSEntryChapter
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.PlaybackPreferences
import tachiyomi.domain.entry.model.PlayerQualityMode
import tachiyomi.domain.entry.model.PreferredHeight
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.entry.repository.PlaybackPreferencesRepository
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.domain.source.service.SourceManager
import kotlin.time.Duration.Companion.milliseconds

internal class ResolveVideoStream(
    private val videoRepository: EntryRepository,
    private val entryChapterRepository: EntryChapterRepository,
    private val playbackPreferencesRepository: PlaybackPreferencesRepository,
    private val videoSourceManager: SourceManager,
    private val animeDownloadCache: AnimeDownloadCache,
    private val streamTypeProbe: StreamTypeProbe,
    /** Whether the device is on a network now; without one, only episodes on the device can play. */
    private val isOnline: () -> Boolean,
    private val sourceInitTimeoutMs: Long = SOURCE_INIT_TIMEOUT_MS,
    private val streamFetchTimeoutMs: Long = STREAM_FETCH_TIMEOUT_MS,
    /** The height to start a series at before one is picked in the player; null leaves it to the source. */
    private val preferredHeight: () -> PreferredHeight? = { null },
) : VideoStreamResolver {

    override val sourceReplacements: Flow<Unit> = videoSourceManager.replacements()

    override suspend fun awaitReplacement(source: UnifiedSource) = videoSourceManager.awaitReplacement(source)

    override suspend operator fun invoke(
        entryId: Long,
        chapterId: Long,
        ownerEntryId: Long,
        selection: PlaybackSelection?,
        onAskSource: () -> Unit,
    ): Result {
        val visibleEntry = runCatchingCancellable { videoRepository.getEntryById(entryId) }
            .getOrElse { return Result.Error(Reason.VideoNotFound) }
            ?: return Result.Error(Reason.VideoNotFound)
        val ownerEntry = runCatchingCancellable { videoRepository.getEntryById(ownerEntryId) }
            .getOrElse { return Result.Error(Reason.VideoNotFound) }
            ?: return Result.Error(Reason.VideoNotFound)
        val chapter = entryChapterRepository.getChapterById(chapterId)
            ?: return Result.Error(Reason.EpisodeNotFound)

        if (chapter.entryId != ownerEntry.id) {
            return Result.Error(Reason.EpisodeMismatch)
        }

        val savedPreferences = playbackPreferencesRepository.getByEntryId(ownerEntry.id)
            ?: defaultPlaybackPreferences(ownerEntry.id)

        var download = openDownload(visibleEntry, ownerEntry, chapter, savedPreferences)
        download.playback?.let { return it }

        val initialized = withTimeoutOrNull(sourceInitTimeoutMs.milliseconds) {
            videoSourceManager.isInitialized.first { it }
        } == true

        if (initialized) {
            download = openDownload(visibleEntry, ownerEntry, chapter, savedPreferences)
            download.playback?.let { return it }
        }

        // No downloaded episode plays — if offline, fail with a clear message. The person's own files are on the device.
        if (ownerEntry.source != LOCAL_SOURCE_ID && !isOnline()) {
            return Result.Error(if (download.damaged) Reason.OfflineDamagedDownload else Reason.OfflineNoDownload)
        }

        // Online path: wait for full source initialization before network requests.
        if (!initialized) {
            return Result.Error(Reason.SourceLoadTimeout)
        }

        val source = videoSourceManager.get(ownerEntry.source)
            ?: return Result.Error(Reason.SourceNotFound)

        if (ownerEntry.source != LOCAL_SOURCE_ID) onAskSource()
        val result = videoSourceManager.retryingOnReplacement(source, failed = { it is Result.Error }) { asked ->
            listStreams(asked, visibleEntry, ownerEntry, chapter, savedPreferences, selection)
        }
        return if (download.damaged && result is Result.Success) {
            result.copy(downloadProblem = DownloadProblem.Damaged)
        } else {
            result
        }
    }

    private suspend fun listStreams(
        source: UnifiedSource,
        visibleEntry: Entry,
        ownerEntry: Entry,
        chapter: EntryChapter,
        savedPreferences: PlaybackPreferences,
        selection: PlaybackSelection?,
    ): Result {
        val requestedSelection = selection ?: PlaybackSelection(
            dubKey = savedPreferences.dubKey,
            serverKey = savedPreferences.serverKey,
            streamKey = savedPreferences.streamKey,
            sourceQualityKey = savedPreferences.sourceQualityKey,
        )
        val sourceEpisode = chapter.toSEntryChapter()
        val pickedHeight = savedPreferences.toAdaptiveQualityPreference().heightOrNull()?.let(PreferredHeight::Near)

        logcat(LogPriority.DEBUG) {
            "ResolveVideoStream: start entryId=${visibleEntry.id} episodeId=${chapter.id} source=${ownerEntry.source}"
        }
        val media = runCatchingCancellable {
            waitingOnSource {
                withTimeoutOrNull(streamFetchTimeoutMs.milliseconds) {
                    source.getMedia(sourceEpisode, requestedSelection)
                }
            } ?: return Result.Error(Reason.StreamFetchTimeout)
        }.getOrElse {
            logcat(LogPriority.DEBUG, it) {
                "ResolveVideoStream: source.getMedia threw for entryId=${visibleEntry.id} episodeId=${chapter.id}"
            }
            return Result.Error(Reason.StreamFetchFailed(it))
        }

        val firstPlaybackData = (media as? EntryMedia.Playback)?.descriptor
            ?: return Result.Error(Reason.NoStreams)
        val wantedHeight = pickedHeight ?: preferredHeight().takeIf { requestedSelection.sourceQualityKey == null }
        val playbackData = if (wantedHeight != null) {
            withSourceQualityNear(wantedHeight, source, sourceEpisode, requestedSelection, firstPlaybackData)
        } else {
            firstPlaybackData
        }
        logcat(LogPriority.DEBUG) {
            "ResolveVideoStream: source.getMedia returned ${playbackData.streams.size} streams for entryId=${visibleEntry.id} episodeId=${chapter.id}"
        }

        val playableStreams = playableCandidates(source, playbackData.streams)
            .map { it.copy(subtitles = it.subtitles.filter { subtitle -> subtitle.request.url.isNotBlank() }) }
        val rankedStreams = rankStreams(
            streams = playableStreams,
            savedKey = requestedSelection.streamKey,
            sourceKey = playbackData.selection.streamKey,
            preferredHeight = preferredHeight(),
            pickedHeight = pickedHeight,
        )
        val stream = rankedStreams.firstOrNull() ?: return Result.Error(
            if (playbackData.streams.any { it.isTorrent }) Reason.TorrentOnly else Reason.NoStreams,
            playbackData,
        )

        val resolvedPlaybackData = playbackData.copy(
            streams = playableStreams,
            selection = playbackData.selection.copy(
                streamKey = streamChoiceKey(stream),
            ),
        )
        val resolvedSelection = resolvedPlaybackData.selection

        return Result.Success(
            visibleEntry = visibleEntry,
            ownerEntry = ownerEntry,
            chapter = chapter,
            playbackData = resolvedPlaybackData,
            stream = stream,
            rankedStreams = rankedStreams,
            preferences = savedPreferences.copy(
                dubKey = resolvedSelection.dubKey,
                serverKey = resolvedSelection.serverKey,
                streamKey = resolvedSelection.streamKey,
                sourceQualityKey = resolvedSelection.sourceQualityKey,
            ),
            source = source,
        )
    }

    override suspend fun resolveLink(
        result: Result.Success,
        resolvedStreams: ResolvedStreamCache?,
        explicitPick: Boolean,
    ): Result {
        val sourceEpisode = result.chapter.toSEntryChapter()
        val selection = result.playbackData.selection
        // The instance the stream that plays got its link from: its replacement when an update closed the one that
        // listed it meanwhile.
        var linkedBy = result.source
        val resolve: suspend (VideoStream) -> VideoStream = { stream ->
            val listedBy = result.source ?: videoSourceManager.get(result.ownerEntry.source)
                ?: throw SourceMissingException()
            videoSourceManager.retryingOnReplacement(listedBy, failed = { it.isFailure }) { asked ->
                runCatchingCancellable {
                    waitingOnSource { resolveDeferredStream(asked, sourceEpisode, stream, streamFetchTimeoutMs) }
                }.onSuccess { linkedBy = asked }
            }.getOrThrow()
        }
        val stream = firstPlayableStream(result.rankedStreams, explicitPick) { candidate ->
            linkedBy = result.source
            val linked = when {
                candidate.request != null -> candidate
                resolvedStreams != null -> resolvedStreams.getOrResolve(
                    result.chapter.id,
                    selection,
                    candidate,
                    resolve,
                )
                else -> resolve(candidate)
            }
            waitingOnSource { streamTypeProbe.typed(linked) }
        }.getOrElse { cause ->
            val reason = when (cause) {
                is SourceMissingException -> Reason.SourceNotFound
                is StreamResolveTimeoutException -> Reason.StreamFetchTimeout
                is TorrentStreamException -> Reason.TorrentOnly
                else -> Reason.StreamFetchFailed(cause)
            }
            return Result.Error(reason, result.playbackData)
        }
        return result.copy(
            playbackData = result.playbackData.copy(selection = selection.copy(streamKey = streamChoiceKey(stream))),
            stream = stream,
            source = linkedBy,
        )
    }

    /**
     * Asks again when the source answered with another of its qualities than the one nearest [height], the title's own
     * or, before any quality was saved for the title, the preferred one: sources then pick on their own, often the
     * lowest. The quality resolved here is saved with the server once the episode plays. Any failure keeps the first
     * answer.
     */
    private suspend fun withSourceQualityNear(
        height: PreferredHeight,
        source: UnifiedSource,
        sourceEpisode: SEntryChapter,
        requestedSelection: PlaybackSelection,
        playbackData: PlaybackDescriptor,
    ): PlaybackDescriptor {
        val preferredKey = pickPreferredSourceQuality(playbackData.sourceQualities, height)
        val answered = setOf(playbackData.selection.sourceQualityKey, requestedSelection.sourceQualityKey)
        if (preferredKey == null || preferredKey in answered) return playbackData
        val media = runCatchingCancellable {
            waitingOnSource {
                withTimeoutOrNull(streamFetchTimeoutMs.milliseconds) {
                    source.getMedia(sourceEpisode, requestedSelection.copy(sourceQualityKey = preferredKey))
                }
            }
        }.getOrNull()
        return (media as? EntryMedia.Playback)?.descriptor?.takeIf { it.streams.isNotEmpty() } ?: playbackData
    }

    sealed interface Result {
        data class Success(
            val visibleEntry: Entry,
            val ownerEntry: Entry,
            val chapter: EntryChapter,
            val playbackData: PlaybackDescriptor,
            val stream: VideoStream,
            /** Every stream of the selection in the order they are tried, starting with [stream]. */
            val rankedStreams: List<VideoStream>,
            /**
             * The title's saved preferences with the listed selection in place of the saved one. Nothing here is
             * saved: the player saves the selection once it plays.
             */
            val preferences: PlaybackPreferences,
            /**
             * The source instance [stream] came from, whose answer holds while no update replaced it. Null for a
             * downloaded file, which plays without its source.
             */
            val source: UnifiedSource?,
            val downloadProblem: DownloadProblem? = null,
        ) : Result {
            /** Plays a downloaded file; its selection is the download's, never saved as the title's. */
            val downloaded: Boolean get() = source == null
        }

        /** [playbackData] is the episode's options when the source listed them before the failure, servers included. */
        data class Error(val reason: Reason, val playbackData: PlaybackDescriptor? = null) : Result
    }

    /** What is wrong with the episode's download, which the episode plays in spite of. */
    enum class DownloadProblem {
        /** It can't play, so the episode plays from its source. */
        Damaged,
        SubtitlesMissing,
    }

    sealed interface Reason {
        data object VideoNotFound : Reason

        data object EpisodeNotFound : Reason

        data object EpisodeMismatch : Reason

        data object SourceLoadTimeout : Reason

        data object SourceNotFound : Reason

        data object NoStreams : Reason

        data object TorrentOnly : Reason

        data object StreamFetchTimeout : Reason

        data object OfflineNoDownload : Reason

        data object OfflineDamagedDownload : Reason

        /** The source answered a dub or server the viewer picked with another one: it doesn't offer the pick here. */
        data object PickNotOffered : Reason

        data class StreamFetchFailed(val cause: Throwable) : Reason

        /** The file of the person's own episode is only on the sync server, and [explanation] says why it didn't come. */
        data class FileNotHere(val explanation: StringResource) : Reason
    }

    private class OpenedDownload(val playback: Result.Success?, val damaged: Boolean)

    private fun openDownload(
        visibleEntry: Entry,
        ownerEntry: Entry,
        chapter: EntryChapter,
        savedPreferences: PlaybackPreferences,
    ): OpenedDownload {
        // A download plays without its source, whose extension may be uninstalled or unable to load
        val sourceCandidates = listOf(visibleEntry.source, ownerEntry.source)
            .distinct()
            .map(videoSourceManager::getOrStub)
        val entryCandidates = listOf(visibleEntry, ownerEntry).distinctBy(Entry::id)

        var damaged = false
        for (entry in entryCandidates) {
            for (source in sourceCandidates) {
                val episodePackage = animeDownloadCache.openEpisode(chapter, entry.downloadFolderTitle, source)
                if (episodePackage is EpisodePackage.Damaged) damaged = true
                if (episodePackage !is EpisodePackage.Playable) continue
                val downloaded = readDownloadedPlayback(episodePackage) ?: continue

                val playback = Result.Success(
                    visibleEntry = visibleEntry,
                    ownerEntry = ownerEntry,
                    chapter = chapter,
                    playbackData = downloaded.playbackData,
                    stream = downloaded.stream,
                    rankedStreams = listOf(downloaded.stream),
                    preferences = savedPreferences,
                    source = null,
                    downloadProblem = DownloadProblem.SubtitlesMissing.takeIf { episodePackage.subtitlesMissing },
                )
                return OpenedDownload(playback, damaged = false)
            }
        }
        return OpenedDownload(playback = null, damaged = damaged)
    }

    private fun readDownloadedPlayback(episodePackage: EpisodePackage.Playable): DownloadedPlaybackData? {
        val manifest = episodePackage.manifest
        val files = episodePackage.files

        if (manifest != null) {
            val videoFile = resolveDownloadedVideoFile(files, manifest) ?: return null
            val subtitles = manifest.subtitles.mapNotNull { subtitle ->
                val subtitleFile = files[subtitle.fileName]?.file ?: return@mapNotNull null
                VideoSubtitle(
                    request = VideoRequest(subtitleFile.uri),
                    label = subtitle.label,
                    language = subtitle.language,
                    mimeType = subtitle.mimeType,
                    key = subtitle.key,
                    isDefault = subtitle.isDefault,
                    isForced = subtitle.isForced,
                )
            }
            val audioTracks = manifest.audioTracks.mapNotNull { track ->
                val audioFile = files[track.fileName]?.file ?: return@mapNotNull null
                VideoAudioTrack(
                    request = VideoRequest(audioFile.uri),
                    label = track.label,
                    language = track.language,
                    mimeType = track.mimeType,
                    type = track.streamType,
                    key = track.key,
                    isDefault = track.isDefault,
                )
            }
            val stream = VideoStream(
                request = VideoRequest(videoFile.uri),
                label = manifest.video.label,
                type = manifest.video.streamType,
                mimeType = manifest.video.mimeType,
                key = manifest.selection.streamKey.orEmpty(),
                subtitles = subtitles,
                audioTracks = audioTracks,
                markers = manifest.markers,
                mpvOptions = manifest.video.mpvOptions,
            )
            return DownloadedPlaybackData(
                playbackData = PlaybackDescriptor(
                    selection = manifest.selection,
                    streams = listOf(stream),
                ),
                stream = stream,
            )
        }

        val videoFile = files.values.firstOrNull { file ->
            val name = file.name.orEmpty()
            LEGACY_VIDEO_EXTENSIONS.any { name.endsWith(it, ignoreCase = true) }
        }?.file ?: return null
        val isHls = videoFile.name?.endsWith(".m3u8", ignoreCase = true) == true ||
            videoFile.name?.endsWith(".m3u", ignoreCase = true) == true
        val stream = VideoStream(
            request = VideoRequest(videoFile.uri),
            label = "Downloaded",
            type = if (isHls) VideoStreamType.HLS else VideoStreamType.PROGRESSIVE,
            key = DOWNLOADED_STREAM_KEY,
        )
        return DownloadedPlaybackData(
            playbackData = PlaybackDescriptor(
                selection = PlaybackSelection(streamKey = DOWNLOADED_STREAM_KEY),
                streams = listOf(stream),
            ),
            stream = stream,
        )
    }

    private fun resolveDownloadedVideoFile(
        files: Map<String, ListedStorageFile>,
        manifest: AnimeDownloadManifest,
    ): StorageFile? {
        if (manifest.video.streamType != VideoStreamType.HLS) {
            return files[manifest.video.fileName]?.file
        }

        val preferredNames = buildList {
            add(DOWNLOADED_HLS_ROOT_PLAYLIST)
            add(DOWNLOADED_HLS_LEGACY_ROOT_PLAYLIST)
            add(manifest.video.fileName)
            manifest.video.fileName.substringBeforeLast('.').takeIf(String::isNotBlank)?.let { baseName ->
                add("$baseName.m3u8")
                add("$baseName.m3u")
            }
        }.distinct()
        preferredNames.firstNotNullOfOrNull(files::get)?.let { return it.file }

        return files.values.firstOrNull { file ->
            file.name?.endsWith(".m3u8", ignoreCase = true) == true ||
                file.name?.endsWith(".m3u", ignoreCase = true) == true
        }?.file
    }

    private fun defaultPlaybackPreferences(entryId: Long): PlaybackPreferences {
        return PlaybackPreferences(
            entryId = entryId,
            dubKey = null,
            streamKey = null,
            sourceQualityKey = null,
            subtitleKey = null,
            playerQualityMode = PlayerQualityMode.AUTO,
            playerQualityHeight = null,
            subtitleOffsetX = null,
            subtitleOffsetY = null,
            subtitleTextSize = null,
            subtitleTextColor = null,
            subtitleBackgroundColor = null,
            subtitleBackgroundOpacity = null,
            updatedAt = 0L,
        )
    }

    private companion object {
        private const val DOWNLOADED_HLS_ROOT_PLAYLIST = "video.m3u8"
        private const val DOWNLOADED_HLS_LEGACY_ROOT_PLAYLIST = "video.m3u"
        private const val DOWNLOADED_STREAM_KEY = "downloaded"
        private val LEGACY_VIDEO_EXTENSIONS = listOf(".mp4", ".mkv", ".m3u8", ".m3u")
        private const val SOURCE_INIT_TIMEOUT_MS = 5_000L
        private const val STREAM_FETCH_TIMEOUT_MS = 15_000L
    }
}

private data class DownloadedPlaybackData(
    val playbackData: PlaybackDescriptor,
    val stream: VideoStream,
)

private inline fun <T> runCatchingCancellable(block: () -> T): Result<T> {
    return try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }
}

/** A stream needs its source to resolve its link, and the source isn't installed. */
private class SourceMissingException : IllegalStateException("The episode's source isn't installed")
