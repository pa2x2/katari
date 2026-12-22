package app.katari.entry.interactions.anime.download
import app.katari.entry.interactions.anime.download.model.AnimeDownload
import app.katari.entry.interactions.anime.download.model.AnimeDownloadFailure
import app.katari.entry.interactions.download.EntryDownloadEntryIdentity
import app.katari.entry.interactions.download.EntryDownloadEvent
import app.katari.entry.interactions.download.EntryDownloadQueuePolicy
import app.katari.entry.interactions.download.EntryDownloadWorkController
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.DownloadPreferences
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.nameOf
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.*

internal class AnimeDownloadManager(
    private val cache: AnimeDownloadCache,
    private val provider: AnimeDownloadProvider,
    private val downloader: AnimeDownloader,
    private val sourceManager: SourceManager,
    private val store: AnimeDownloadStore,
    private val workController: EntryDownloadWorkController,
    private val scope: CoroutineScope,
) {

    private val _queueState = MutableStateFlow<List<AnimeDownload>>(emptyList())
    val queueState = _queueState.asStateFlow()
    val cacheChanges = cache.changes

    private val _isRunning = MutableStateFlow(false)
    val isRunning = _isRunning.asStateFlow()

    private val _events = MutableSharedFlow<EntryDownloadEvent>(replay = 16, extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    private var processorJob: Job? = null
    private var activeDownloadJob: Job? = null
    private val queueMutationLock = Any()
    private val initialized = CompletableDeferred<Unit>()

    @Volatile
    private var activeDownload: ActiveDownload? = null

    init {
        scope.launch {
            try {
                val downloads = store.restore()
                if (downloads.isNotEmpty()) {
                    mergeRestoredQueue(downloads)
                    workController.resumeIfRequested()
                } else {
                    synchronized(queueMutationLock) {
                        rewriteStoredQueue()
                    }
                }
            } finally {
                initialized.complete(Unit)
            }
        }
    }

    /** Starts the queue, trying every failed download again. */
    fun startDownloads() = startDownloads(queueState.value.map { it.episode.id })

    /** Starts the queue, trying those of [episodeIds] that failed again; other failed downloads stay failed. */
    fun startDownloads(episodeIds: Collection<Long>) {
        if (queueState.value.isEmpty()) return
        queueState.value.forEach { download ->
            val staysFailed = download.status == AnimeDownload.State.ERROR && download.episode.id !in episodeIds
            if (
                !staysFailed &&
                download.status != AnimeDownload.State.DOWNLOADED &&
                download.status != AnimeDownload.State.RESOLVING &&
                download.status != AnimeDownload.State.DOWNLOADING
            ) {
                download.status = AnimeDownload.State.QUEUE
                download.failure = null
            }
        }
        workController.start()
    }

    fun startDownloadsNow(episodeIds: Collection<Long>) {
        reorderQueue(
            EntryDownloadQueuePolicy.promote(
                queue = queueState.value,
                keys = episodeIds,
                keyOf = { it.episode.id },
                isActive = {
                    it.status == AnimeDownload.State.RESOLVING ||
                        it.status == AnimeDownload.State.DOWNLOADING
                },
            ),
        )
        startDownloads(episodeIds)
    }

    fun pauseDownloads() {
        workController.stop()
        processorJob?.cancel()
        processorJob = null
        if (queueState.value.isEmpty()) {
            _isRunning.value = false
            return
        }
        queueState.value
            .filter { it.status == AnimeDownload.State.RESOLVING || it.status == AnimeDownload.State.DOWNLOADING }
            .forEach { it.status = AnimeDownload.State.QUEUE }
        _isRunning.value = false
    }

    fun clearQueue() {
        workController.stop()
        val removed: List<AnimeDownload>
        val processor: Job?
        synchronized(queueMutationLock) {
            removed = _queueState.value
            _queueState.value = emptyList()
            processor = processorJob
            processorJob?.cancel()
            processorJob = null
            _isRunning.value = false
            store.clear()
        }
        discardStaging(removed, writer = processor)
    }

    fun queueEpisodes(
        anime: Entry,
        episodes: List<EntryChapter>,
        preferences: DownloadPreferences,
        autoStart: Boolean = true,
    ) {
        if (episodes.isEmpty()) return

        val newDownloads = episodes
            .sortedByDescending { it.sourceOrder }
            .map {
                AnimeDownload(
                    anime = anime,
                    episode = it,
                    preferences = preferences.copy(entryId = anime.id),
                )
            }

        if (newDownloads.isEmpty()) {
            if (autoStart) {
                startDownloads()
            }
            return
        }

        synchronized(queueMutationLock) {
            val episodeIds = episodes.map(EntryChapter::id).toSet()
            _queueState.update { current ->
                current.filterNot { it.episode.id in episodeIds } + newDownloads
            }
            rewriteStoredQueue()
        }
        if (autoStart) {
            startDownloads()
        }
    }

    fun removeFromQueue(episodeIds: Collection<Long>) {
        if (episodeIds.isEmpty()) return
        val toRemove = queueState.value.filter { it.episode.id in episodeIds }
        if (toRemove.isEmpty()) return

        val removesActiveDownload = isActiveEpisodeBeingRemoved(activeDownload?.episodeId, episodeIds)
        synchronized(queueMutationLock) {
            _queueState.update { current -> current.filterNot { it.episode.id in episodeIds } }
            store.removeAll(toRemove)
        }
        val activeJob = activeDownloadJob.takeIf { removesActiveDownload }
        activeJob?.cancel()
        discardStaging(toRemove, writer = activeJob)

        if (queueState.value.isEmpty()) {
            _isRunning.value = false
        }
    }

    fun reorderQueue(downloads: List<AnimeDownload>) {
        updateQueue(
            EntryDownloadQueuePolicy.reorderPending(
                queue = queueState.value,
                requested = downloads,
                keyOf = { it.episode.id },
                isActive = {
                    it.status == AnimeDownload.State.RESOLVING ||
                        it.status == AnimeDownload.State.DOWNLOADING
                },
            ),
        )
    }

    suspend fun deleteEpisodes(anime: Entry, episodes: List<EntryChapter>) {
        withIOContext {
            if (episodes.isEmpty()) return@withIOContext
            removeFromQueue(episodes.map(EntryChapter::id))
            val (_, episodeDirs) = provider.findEpisodeDirs(episodes, anime, sourceManager.getOrStub(anime.source))
            episodeDirs.forEach { it.delete() }
            cache.removeEpisodes(episodes, anime)
        }
    }

    suspend fun deleteAnime(anime: Entry): Boolean {
        return withIOContext {
            val queuedEpisodeIds = queueState.value
                .filter { it.anime.id == anime.id }
                .map { it.episode.id }
            removeFromQueue(queuedEpisodeIds)
            val animeDirectory = provider.findAnimeDir(anime.downloadFolderTitle, sourceManager.getOrStub(anime.source))
            val removed = animeDirectory == null || animeDirectory.delete() || !animeDirectory.exists()
            if (!removed) return@withIOContext false
            cache.removeAnime(anime)
            true
        }
    }

    fun renameSource(oldSource: UnifiedSource, newSource: UnifiedSource) {
        if (provider.renameSource(oldSource, newSource)) cache.invalidateCache()
    }

    suspend fun renameAnime(anime: Entry, newTitle: String) {
        withIOContext {
            val source = sourceManager.getOrStub(anime.source)
            val queuedEpisodeIds = queueState.value
                .filter { it.anime.id == anime.id }
                .map { it.episode.id }
            removeFromQueue(queuedEpisodeIds)
            if (provider.renameEntry(source, anime, newTitle)) cache.invalidateCache()
        }
    }

    /**
     * Moves [episode]'s download stored under the name [former] gives it, the episode as it was before its name or URL
     * changed, to the name it has now. When it is also downloaded under the new name, as when it was downloaded again
     * after the change, that download stays and the former one is deleted.
     */
    suspend fun moveRenamedEpisode(anime: Entry, former: EntryChapter, episode: EntryChapter) {
        withIOContext {
            val source = sourceManager.getOrStub(anime.source)
            val animeDir = provider.findAnimeDir(anime.downloadFolderTitle, source) ?: return@withIOContext
            val formerDownload = provider.getValidEpisodeDirNames(former.name, former.url)
                .firstNotNullOfOrNull(animeDir::findFile)
                ?: return@withIOContext
            val formerName = checkNotNull(formerDownload.name) { "Episode download has no name" }
            val currentNames = provider.getValidEpisodeDirNames(episode.name, episode.url)
            if (formerName in currentNames) return@withIOContext

            if (currentNames.any { animeDir.findFile(it) != null }) {
                if (formerDownload.delete()) cache.removeEpisodeDirs(setOf(formerName), anime)
                return@withIOContext
            }

            val name = provider.getEpisodeDirName(episode.name, episode.url)
            if (!provider.renameEpisodePackage(animeDir, formerName, name)) {
                logcat(LogPriority.ERROR) { "Failed to move renamed episode download: $formerName" }
                return@withIOContext
            }
            cache.removeEpisodeDirs(setOf(formerName), anime)
            cache.addEpisode(name, animeDir, anime)
        }
    }

    fun isEpisodeDownloaded(
        episodeName: String,
        episodeUrl: String,
        animeTitle: String,
        sourceId: Long,
        skipCache: Boolean = false,
    ): Boolean {
        return cache.isEpisodeDownloaded(episodeName, episodeUrl, animeTitle, sourceId, skipCache)
    }

    /** Returns the ids of the downloaded episodes among [episodes], all of [anime]. */
    fun getDownloadedEpisodeIds(episodes: List<EntryChapter>, anime: Entry): Set<Long> {
        return cache.getDownloadedEpisodeIds(episodes, anime.downloadFolderTitle, anime.source)
    }

    // Episode lists look each of their episodes up in the same queue
    @Volatile
    private var queueIndex: QueueIndex? = null

    private class QueueIndex(val queue: List<AnimeDownload>, val byEpisodeId: Map<Long, AnimeDownload>)

    /** Returns the queued downloads by episode id, built once per queue change. */
    fun getQueuedDownloadsByEpisodeId(): Map<Long, AnimeDownload> {
        val queue = queueState.value
        queueIndex?.takeIf { it.queue === queue }?.let { return it.byEpisodeId }
        return queue.associateBy { it.episode.id }.also { queueIndex = QueueIndex(queue, it) }
    }

    fun hasDownloads(anime: Entry): Boolean {
        return cache.hasDownloads(anime)
    }

    fun filterWithDownloads(animes: List<Entry>): List<Entry> {
        return cache.filterWithDownloads(animes)
    }

    fun getTotalDownloadCount(): Int {
        return cache.getTotalDownloadCount()
    }

    fun statusFlow(): Flow<AnimeDownload> = merge(
        addedToQueueFlow(),
        queueState.flatMapLatest { downloads ->
            downloads
                .map { download ->
                    download.statusFlow.drop(1).map { download }
                }
                .merge()
        },
    )

    fun progressFlow(): Flow<AnimeDownload> = queueState
        .flatMapLatest { downloads ->
            downloads
                .map { download ->
                    download.progressFlow.drop(1).map { download }
                }
                .merge()
        }
        .onStart {
            emitAll(
                queueState.value.filter { download -> download.status == AnimeDownload.State.DOWNLOADING }.asFlow(),
            )
        }

    private fun updateQueue(downloads: List<AnimeDownload>) {
        synchronized(queueMutationLock) {
            _queueState.value = downloads
            rewriteStoredQueue()
        }
    }

    private fun mergeRestoredQueue(restored: List<AnimeDownload>) {
        synchronized(queueMutationLock) {
            val current = _queueState.value
            _queueState.value = mergeRestoredDownloads(restored, current)
            rewriteStoredQueue()
        }
    }

    private fun rewriteStoredQueue() {
        store.clear()
        store.addAll(_queueState.value)
    }

    private fun addedToQueueFlow(): Flow<AnimeDownload> = flow {
        var previousEpisodeIds = emptySet<Long>()
        queueState.collect { downloads ->
            val currentEpisodeIds = downloads.mapTo(mutableSetOf()) { it.episode.id }
            downloads.filter { it.episode.id !in previousEpisodeIds }.forEach { emit(it) }
            previousEpisodeIds = currentEpisodeIds
        }
    }

    suspend fun hasPendingDownloads(): Boolean {
        initialized.await()
        return queueState.value.any { it.status == AnimeDownload.State.QUEUE }
    }

    suspend fun runDownloadsUntilIdle() {
        initialized.await()
        if (queueState.value.isEmpty()) return
        val processorToken = Any()
        processorJob = currentCoroutineContext()[Job]
        _isRunning.value = true
        try {
            while (_isRunning.value) {
                val next = queueState.value.firstOrNull { it.status == AnimeDownload.State.QUEUE } ?: break
                try {
                    activeDownload = ActiveDownload(next.episode.id, processorToken)
                    val failure = coroutineScope {
                        val job = async { downloader.download(next) }
                        activeDownloadJob = job
                        try {
                            job.await()
                        } finally {
                            if (activeDownloadJob === job) activeDownloadJob = null
                        }
                    }
                    if (failure == null) {
                        synchronized(queueMutationLock) {
                            _queueState.update { current -> current.filterNot { it.episode.id == next.episode.id } }
                            store.remove(next)
                        }
                    } else {
                        next.progress = 0
                        next.failure = failure
                        next.status = AnimeDownload.State.ERROR
                        reportError(next, failure)
                    }
                } catch (e: CancellationException) {
                    if (queueState.value.any { it.episode.id == next.episode.id }) {
                        next.status = AnimeDownload.State.QUEUE
                        rewriteStoredQueue()
                        throw e
                    }
                    continue
                } catch (e: Throwable) {
                    logcat(LogPriority.ERROR, e) { "Failed to download ${next.anime.title} - ${next.episode.name}" }
                    next.progress = 0
                    val failure = AnimeDownloadFailure(AnimeDownloadFailure.Reason.RAISED, e)
                    next.failure = failure
                    next.status = AnimeDownload.State.ERROR
                    reportError(next, failure)
                } finally {
                    if (activeDownload?.processorToken === processorToken) {
                        activeDownload = null
                    }
                }
            }
        } finally {
            _isRunning.value = false
            if (activeDownload?.processorToken === processorToken) activeDownload = null
            if (processorJob === currentCoroutineContext()[Job]) processorJob = null
        }
    }

    /**
     * Deletes what attempts to download [downloads] left in their staging folders, which only a retry would have used,
     * once [writer], an attempt that may still be writing to one, has stopped.
     */
    private fun discardStaging(downloads: List<AnimeDownload>, writer: Job?) {
        if (downloads.isEmpty()) return
        scope.launch {
            writer?.join()
            withIOContext {
                downloads.forEach { download ->
                    val source = sourceManager.getOrStub(download.anime.source)
                    provider.discardEpisodePackage(
                        episodeName = download.episode.name,
                        episodeUrl = download.episode.url,
                        animeTitle = download.anime.downloadFolderTitle,
                        source = source,
                    )
                }
            }
        }
    }

    private fun reportError(download: AnimeDownload, failure: AnimeDownloadFailure) {
        _events.tryEmit(
            EntryDownloadEvent.Error(
                entryType = EntryType.ANIME,
                entryIdentity = EntryDownloadEntryIdentity.from(download.anime),
                title = download.anime.title,
                subtitle = download.anime.nameOf(download.episode),
                failure = failure.toEntryDownloadFailure(download.anime.source),
            ),
        )
    }

    companion object {
        const val TMP_DIR_SUFFIX = "_tmp"
    }

    private data class ActiveDownload(
        val episodeId: Long,
        val processorToken: Any,
    )
}

internal fun isActiveEpisodeBeingRemoved(activeEpisodeId: Long?, episodeIds: Collection<Long>): Boolean {
    return activeEpisodeId != null && activeEpisodeId in episodeIds
}

internal fun mergeRestoredDownloads(
    restored: List<AnimeDownload>,
    current: List<AnimeDownload>,
): List<AnimeDownload> {
    val currentEpisodeIds = current.mapTo(mutableSetOf()) { it.episode.id }
    return restored.filterNot { it.episode.id in currentEpisodeIds } + current
}
