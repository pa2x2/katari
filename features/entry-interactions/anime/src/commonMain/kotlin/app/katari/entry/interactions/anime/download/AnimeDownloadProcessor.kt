package app.katari.entry.interactions.anime.download

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.anime.download.model.AnimeDownload
import app.katari.entry.interactions.anime.download.options.OPTION_AUDIO
import app.katari.entry.interactions.anime.download.options.OPTION_DUB
import app.katari.entry.interactions.anime.download.options.OPTION_QUALITY
import app.katari.entry.interactions.anime.download.options.OPTION_SERVER
import app.katari.entry.interactions.anime.download.options.OPTION_SUBTITLE
import app.katari.entry.interactions.anime.download.options.audioOptions
import app.katari.entry.interactions.anime.download.options.dubOptions
import app.katari.entry.interactions.anime.download.options.qualityOptions
import app.katari.entry.interactions.anime.download.options.serverOptions
import app.katari.entry.interactions.anime.download.options.subtitleOptions
import app.katari.entry.interactions.anime.download.quality.DownloadQualities
import app.katari.entry.interactions.anime.download.quality.rankDownloadStreams
import app.katari.entry.interactions.anime.runtime.requireAnime
import app.katari.entry.interactions.anime.stream.playableCandidates
import app.katari.entry.interactions.anime.stream.retryingOnReplacement
import app.katari.entry.interactions.anime.stream.streamChoiceKey
import app.katari.entry.interactions.anime.stream.streamHeight
import app.katari.entry.interactions.download.EntryBulkDownloadCandidateProcessor
import app.katari.entry.interactions.download.EntryChapterMove
import app.katari.entry.interactions.download.EntryDownloadOptionSelection
import app.katari.entry.interactions.download.EntryDownloadOptions
import app.katari.entry.interactions.download.EntryDownloadOptionsProcessor
import app.katari.entry.interactions.download.EntryDownloadOwnerResolver
import app.katari.entry.interactions.download.EntryDownloadProcessor
import app.katari.entry.interactions.download.EntryDownloadQueueGroup
import app.katari.entry.interactions.download.EntryDownloadQueueItem
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.interactions.download.EntryDownloadStatus
import app.katari.entry.interactions.download.observeEntryDownloadQueue
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.PlaybackSelection
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import tachiyomi.core.common.storage.totalLength
import tachiyomi.domain.entry.adapter.toSEntryChapter
import tachiyomi.domain.entry.model.DownloadPreferences
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.PreferredHeight
import tachiyomi.domain.entry.repository.DownloadPreferencesRepository
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.entry.repository.PlaybackPreferencesRepository
import tachiyomi.domain.source.service.SourceManager

internal class AnimeDownloadProcessor(
    private val animeDownloadManager: AnimeDownloadManager,
    private val animeDownloadCache: AnimeDownloadCache,
    private val animeDownloadMover: AnimeDownloadMover,
    private val animeDownloadProvider: AnimeDownloadProvider,
    private val downloadQualities: DownloadQualities,
    private val downloadPreferencesRepository: DownloadPreferencesRepository,
    private val playbackPreferencesRepository: PlaybackPreferencesRepository,
    private val sourceManager: SourceManager,
    private val entryChapterRepository: EntryChapterRepository,
    entryRepository: EntryRepository,
) : EntryDownloadProcessor,
    EntryDownloadOptionsProcessor,
    EntryBulkDownloadCandidateProcessor {
    private val ownerResolver = EntryDownloadOwnerResolver(entryRepository)

    override val changes: Flow<Unit> = animeDownloadManager.cacheChanges
    override val isInitializing: Flow<Boolean> = animeDownloadCache.isInitializing
    override val isRunning: Flow<Boolean> = animeDownloadManager.isRunning
    override val queueState: Flow<List<EntryDownloadQueueGroup>> = observeEntryDownloadQueue(
        queue = animeDownloadManager.queueState,
        statusUpdates = animeDownloadManager.statusFlow(),
        progressUpdates = animeDownloadManager.progressFlow(),
    ) { downloads -> downloads.toAnimeEntryDownloadQueueGroups(sourceManager).map { it.requireAnime() } }

    override fun updates(): Flow<EntryDownloadStatus> {
        return merge(
            animeDownloadManager.statusFlow().map { it.toEntryDownloadStatus() },
            animeDownloadManager.progressFlow().map { it.toEntryDownloadStatus() },
        ).map { it.requireAnime() }
    }

    override suspend fun hasPendingDownloads(): Boolean = animeDownloadManager.hasPendingDownloads()

    override suspend fun runDownloadsUntilIdle(only: Set<Long>?) {
        animeDownloadManager.runDownloadsUntilIdle(only)
    }

    override fun startDownloads() {
        animeDownloadManager.startDownloads()
    }

    override fun retryDownloads(chapterIds: Collection<Long>) = animeDownloadManager.startDownloads(chapterIds)

    override fun pauseDownloads() {
        animeDownloadManager.pauseDownloads()
    }

    override fun clearQueue() {
        animeDownloadManager.clearQueue()
    }

    override fun invalidateCache() {
        animeDownloadCache.invalidateCache()
    }

    override fun renameSource(oldSource: UnifiedSource, newSource: UnifiedSource) {
        animeDownloadManager.renameSource(oldSource, newSource)
    }

    override suspend fun renameEntry(entry: Entry, newTitle: String) {
        entry.requireAnime()
        animeDownloadManager.renameAnime(entry, newTitle)
    }

    override fun reorderQueue(items: List<EntryDownloadQueueItem>) {
        items.requireAnime()
        animeDownloadManager.reorderQueue(
            items.mapNotNull { item ->
                animeDownloadManager.queueState.value.firstOrNull { it.episode.id == item.childId }
            },
        )
    }

    override fun reorderSeries(entryId: Long, moveToTop: Boolean) {
        val (series, others) = animeDownloadManager.queueState.value.partition { it.anime.id == entryId }
        animeDownloadManager.reorderQueue(if (moveToTop) series + others else others + series)
    }

    override fun cancelQueuedDownloads(items: List<EntryDownloadQueueItem>) {
        items.requireAnime()
        val episodeIds = items.map { it.childId }
        if (episodeIds.isNotEmpty()) {
            animeDownloadManager.removeFromQueue(episodeIds)
        }
    }

    override suspend fun queue(entry: Entry, chapters: List<EntryChapter>, autoStart: Boolean) {
        entry.requireAnime()
        queueByOwner(entry, chapters, autoStart) { owner -> downloadPreferences(owner) }
    }

    override suspend fun download(entry: Entry, chapters: List<EntryChapter>, startNow: Boolean) {
        entry.requireAnime()
        queueByOwner(entry, chapters, autoStart = false) { owner -> downloadPreferences(owner) }
        startQueuedDownloads(chapters, startNow)
    }

    override suspend fun downloadWithOptions(
        entry: Entry,
        chapters: List<EntryChapter>,
        selection: EntryDownloadOptionSelection,
        startNow: Boolean,
    ) {
        entry.requireAnime()
        queueByOwner(entry, chapters, autoStart = false) { owner ->
            downloadPreferences(owner)
                .picked(selection)
                .copy(entryId = owner.id, updatedAt = System.currentTimeMillis())
                .also { downloadPreferencesRepository.upsert(it) }
        }
        startQueuedDownloads(chapters, startNow)
    }

    override fun resolveDownloadOptions(
        context: PlatformContext,
        entry: Entry,
        chapter: EntryChapter,
        selection: EntryDownloadOptionSelection?,
    ): Flow<EntryDownloadOptions> = flow {
        entry.requireAnime()
        val saved = downloadPreferences(entry)
        val watched = playbackPreferencesRepository.getByEntryId(entry.id)
        val preferences = (selection?.let(saved::picked) ?: saved)
            .let { it.copy(dubKey = it.dubKey ?: watched?.dubKey) }
        val source = sourceManager.get(entry.source) ?: return@flow emit(failedOptions(context, preferences))
        val listed = sourceManager.retryingOnReplacement(source, failed = { it == null }) { asked ->
            val media = runCatching {
                asked.getMedia(
                    chapter.toSEntryChapter(),
                    PlaybackSelection(
                        dubKey = preferences.dubKey,
                        serverKey = preferences.serverKey,
                        streamKey = preferences.streamKey,
                    ),
                )
            }.getOrNull()
            (media as? EntryMedia.Playback)?.descriptor?.let { asked to it }
        } ?: return@flow emit(failedOptions(context, preferences))
        val (listedBy, playback) = listed
        val streams = playableCandidates(listedBy, playback.streams)
        val quality = streams.firstOrNull { streamChoiceKey(it) == preferences.streamKey }
            ?.let(::streamHeight)
            ?.let(PreferredHeight::Near)
            ?: preferences.quality
        // Subtitles and audio tracks belong to a stream; offer the ones of the stream a download would pick. A stream
        // that still has to be resolved shows only the tracks its source listed up front.
        val downloadStream = rankDownloadStreams(streams, playback.selection.streamKey, quality).firstOrNull()

        val otherGroups = listOfNotNull(
            dubOptions(context, playback.dubs, pickedKey = preferences.dubKey, watchedKey = watched?.dubKey),
            serverOptions(context, playback.servers, preferences.serverKey),
            subtitleOptions(
                context = context,
                subtitles = downloadStream?.subtitles.orEmpty().filter { it.request.url.isNotBlank() },
                pickedKey = preferences.subtitleKey,
                watchedKey = watched?.subtitleKey,
            ),
            audioOptions(context, downloadStream?.audioTracks.orEmpty(), preferences.audioKey),
        )
        val freeBytes = animeDownloadProvider.freeBytes()
        emitAll(
            downloadQualities.of(listedBy, chapter.toSEntryChapter(), playback).map { listing ->
                EntryDownloadOptions(
                    groups = listOf(qualityOptions(context, listing.qualities, quality)) + otherGroups,
                    measuring = listing.measuring,
                    freeBytes = freeBytes,
                )
            },
        )
    }

    /** What is offered when the source couldn't list the episode: only what doesn't come from it. */
    private fun failedOptions(context: PlatformContext, preferences: DownloadPreferences) = EntryDownloadOptions(
        groups = listOf(
            qualityOptions(context, DownloadQualities.Unlisted.qualities, preferences.quality),
            dubOptions(context, dubs = emptyList(), pickedKey = null, watchedKey = null),
            subtitleOptions(context, subtitles = emptyList(), pickedKey = preferences.subtitleKey, watchedKey = null),
        ),
        listingFailed = true,
        freeBytes = animeDownloadProvider.freeBytes(),
    )

    override suspend fun resolveBulkDownloadCandidatePool(
        entry: Entry,
        candidates: List<EntryChapter>?,
    ): List<EntryChapter> {
        entry.requireAnime()
        if (candidates != null) return candidates
        val episodes = entryChapterRepository.getChaptersByEntryIdAwait(
            entry.id,
            leaveOutHidden = true,
        )
        val downloadedEpisodeIds = animeDownloadManager.getDownloadedEpisodeIds(episodes, entry)
        return episodes.filterNot { it.id in downloadedEpisodeIds }
    }

    override suspend fun delete(entry: Entry, chapters: List<EntryChapter>) {
        entry.requireAnime()
        animeDownloadManager.deleteEpisodes(entry, chapters)
    }

    override suspend fun deleteEntryDownloads(entry: Entry): Boolean {
        entry.requireAnime()
        return animeDownloadManager.deleteAnime(entry)
    }

    override fun hasDownloads(entry: Entry): Boolean {
        entry.requireAnime()
        return animeDownloadManager.hasDownloads(entry)
    }

    override fun filterWithDownloads(entries: List<Entry>): List<Entry> {
        entries.forEach { it.requireAnime() }
        return animeDownloadManager.filterWithDownloads(entries)
    }

    override fun getDownloadedChapterIds(entry: Entry, chapters: List<EntryChapter>): Set<Long> {
        entry.requireAnime()
        return animeDownloadManager.getDownloadedEpisodeIds(chapters, entry)
    }

    override suspend fun moveDownloads(from: Entry, to: Entry, moves: List<EntryChapterMove>) {
        from.requireAnime()
        animeDownloadMover.move(from, to, moves)
    }

    override fun getTotalDownloadCount(): Int {
        return animeDownloadManager.getTotalDownloadCount()
    }

    override fun isDownloaded(entry: Entry, chapter: EntryChapter, skipCache: Boolean): Boolean {
        entry.requireAnime()
        return animeDownloadManager.isEpisodeDownloaded(
            episodeName = chapter.name,
            episodeUrl = chapter.url,
            animeTitle = entry.downloadFolderTitle,
            sourceId = entry.source,
            skipCache = skipCache,
        )
    }

    override fun getDownloadSize(entry: Entry, chapter: EntryChapter): Long? {
        entry.requireAnime()
        val (_, downloads) =
            animeDownloadProvider.findEpisodeDirs(listOf(chapter), entry, sourceManager.getOrStub(entry.source))
        return downloads.firstOrNull()?.totalLength()
    }

    override fun getStatus(
        entryType: EntryType,
        chapterId: Long,
        chapterName: String,
        chapterScanlator: String?,
        chapterUrl: String,
        entryTitle: String,
        sourceId: Long,
    ): EntryDownloadStatus {
        return animeDownloadManager.getQueuedDownloadsByEpisodeId()[chapterId]
            ?.toEntryDownloadStatus()
            ?: EntryDownloadStatus(
                entryType = EntryType.ANIME,
                chapterId = chapterId,
                state = if (
                    animeDownloadManager.isEpisodeDownloaded(
                        episodeName = chapterName,
                        episodeUrl = chapterUrl,
                        animeTitle = entryTitle,
                        sourceId = sourceId,
                    )
                ) {
                    EntryDownloadState.DOWNLOADED
                } else {
                    EntryDownloadState.NOT_DOWNLOADED
                },
            )
    }

    override fun getStatuses(entry: Entry, chapters: List<EntryChapter>): Map<Long, EntryDownloadStatus> {
        entry.requireAnime()
        val queuedDownloads = animeDownloadManager.getQueuedDownloadsByEpisodeId()
        val downloadedEpisodeIds = animeDownloadManager.getDownloadedEpisodeIds(chapters, entry)
        return chapters.associate { episode ->
            episode.id to (
                queuedDownloads[episode.id]?.toEntryDownloadStatus()
                    ?: EntryDownloadStatus(
                        entryType = EntryType.ANIME,
                        chapterId = episode.id,
                        state = if (episode.id in downloadedEpisodeIds) {
                            EntryDownloadState.DOWNLOADED
                        } else {
                            EntryDownloadState.NOT_DOWNLOADED
                        },
                    )
                )
        }
    }

    override fun cancelQueuedDownload(chapterId: Long): EntryDownloadStatus? {
        val download = animeDownloadManager.queueState.value
            .firstOrNull { it.episode.id == chapterId }
            ?: return null
        animeDownloadManager.removeFromQueue(listOf(chapterId))
        return download.toEntryDownloadStatus().requireAnime()
    }

    private suspend fun downloadPreferences(entry: Entry): DownloadPreferences {
        return downloadPreferencesRepository.getByEntryId(entry.id)
            ?: createDefaultVideoDownloadPreferences(entry.id)
    }

    private suspend fun queueByOwner(
        entry: Entry,
        chapters: List<EntryChapter>,
        autoStart: Boolean,
        preferences: suspend (Entry) -> DownloadPreferences,
    ) {
        val owners = ownerResolver.resolve(entry, chapters)
        owners.forEach { owner ->
            animeDownloadManager.queueEpisodes(
                anime = owner.entry,
                episodes = owner.children,
                preferences = preferences(owner.entry),
                autoStart = false,
            )
        }
        if (autoStart && owners.isNotEmpty()) animeDownloadManager.startDownloads()
    }

    private fun startQueuedDownloads(chapters: List<EntryChapter>, startNow: Boolean) {
        if (startNow) {
            animeDownloadManager.startDownloadsNow(chapters.map(EntryChapter::id))
        } else {
            animeDownloadManager.startDownloads(chapters.map(EntryChapter::id))
        }
    }
}

/** These preferences with the sheet's picks in place; a group the sheet didn't offer keeps its saved choice. */
private fun DownloadPreferences.picked(selection: EntryDownloadOptionSelection): DownloadPreferences {
    val values = selection.values
    val pickedQuality = values[OPTION_QUALITY]
    return copy(
        dubKey = values.selectedValueOr(OPTION_DUB, dubKey),
        serverKey = values.selectedValueOr(OPTION_SERVER, serverKey),
        streamKey = streamKey.takeIf { pickedQuality == null },
        subtitleKey = values.selectedValueOr(OPTION_SUBTITLE, subtitleKey),
        audioKey = values.selectedValueOr(OPTION_AUDIO, audioKey),
        quality = pickedQuality?.let(PreferredHeight::ofDownloadSetting) ?: quality,
    )
}

private fun Map<String, String?>.selectedValueOr(key: String, fallback: String?): String? {
    return if (containsKey(key)) get(key) else fallback
}

private fun createDefaultVideoDownloadPreferences(entryId: Long): DownloadPreferences {
    return DownloadPreferences(
        entryId = entryId,
        dubKey = null,
        streamKey = null,
        subtitleKey = null,
        quality = PreferredHeight.DownloadDefault,
        updatedAt = 0L,
    )
}
