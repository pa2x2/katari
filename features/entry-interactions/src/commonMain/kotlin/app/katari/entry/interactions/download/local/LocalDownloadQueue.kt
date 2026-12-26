package app.katari.entry.interactions.download.local

import app.katari.core.metro.AppCoroutineScope
import app.katari.entry.interactions.download.EntryDownloadFailure
import app.katari.entry.interactions.download.EntryDownloadQueuePolicy
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.interactions.download.EntryDownloadStatus
import app.katari.entry.interactions.download.EntryDownloadWorkController
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.QueuedLocalDownload
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.entry.repository.LocalDownloadQueueRepository
import tachiyomi.source.local.download.LocalChapterDownloads
import tachiyomi.source.local.server.FilePlace
import tachiyomi.source.local.server.LocalTitlePlaces
import tachiyomi.source.local.server.ServerFileException

/**
 * The chapters of local titles that are to come from the server, one after the other. One that came leaves it, and one
 * its device is still sending waits for that.
 */
@Inject
@SingleIn(AppScope::class)
internal class LocalDownloadQueue(
    private val chapterDownloads: LocalChapterDownloads,
    private val stored: LocalDownloadQueueRepository,
    private val entryRepository: EntryRepository,
    private val chapterRepository: EntryChapterRepository,
    private val workController: EntryDownloadWorkController,
    private val places: LocalTitlePlaces,
    @AppCoroutineScope scope: CoroutineScope,
) {
    private val mutableDownloads = MutableStateFlow<List<LocalDownload>>(emptyList())
    val downloads: StateFlow<List<LocalDownload>> = mutableDownloads.asStateFlow()

    private val restored = MutableStateFlow(false)
    val isRestored: StateFlow<Boolean> = restored.asStateFlow()

    private val running = Mutex()
    private val mutableIsRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = mutableIsRunning.asStateFlow()

    private val mutableUpdates = MutableSharedFlow<EntryDownloadStatus>(
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val updates: Flow<EntryDownloadStatus> = mutableUpdates.asSharedFlow()

    @Volatile
    private var active: ActiveDownload? = null

    init {
        scope.launch {
            val before = stored.getAll()
            val downloads = before.load()
            mutableDownloads.update { current ->
                val added = current.mapTo(HashSet()) { it.id }
                downloads.filterNot { it.id in added } + current
            }
            restored.value = true
            launch { resumeWhenSent() }
            store(before.map { it.chapterId })
        }
    }

    fun add(entry: Entry, chapters: List<EntryChapter>) {
        val added = chapters.map { LocalDownload(entry, it) }
        mutableDownloads.update { current ->
            val queued = current.mapTo(HashSet()) { it.id }
            current + added.filterNot { it.id in queued }
        }
        added.forEach { publish(it.id) }
    }

    /** Starts the queue, trying those of [chapterIds] that failed again, all of them for null. */
    fun start(chapterIds: Collection<Long>? = null) {
        val retried = mutableDownloads.value.filter {
            it.state is LocalDownload.State.Failed && (chapterIds == null || it.id in chapterIds)
        }
        retried.forEach { setState(it.id, LocalDownload.State.Queued) }
        if (mutableDownloads.value.isNotEmpty()) workController.start()
    }

    fun pause() = workController.stop()

    fun clear() {
        workController.stop()
        mutableDownloads.value = emptyList()
    }

    fun remove(chapterIds: Collection<Long>) {
        mutableDownloads.update { current -> current.filterNot { it.id in chapterIds } }
        active?.takeIf { it.chapterId in chapterIds }?.work?.cancel()
    }

    /** Puts those of [chapterIds] ahead of the others that wait. */
    fun promote(chapterIds: Collection<Long>) = mutableDownloads.update { current ->
        EntryDownloadQueuePolicy.promote(current, chapterIds, LocalDownload::id, ::isDownloading)
    }

    fun reorder(order: (List<LocalDownload>) -> List<LocalDownload>) = mutableDownloads.update { current ->
        EntryDownloadQueuePolicy.reorderPending(current, order(current), LocalDownload::id, ::isDownloading)
    }

    suspend fun hasPending(): Boolean {
        restored.first { it }
        return mutableDownloads.value.any(::canGo)
    }

    /** Downloads what is queued, of the chapters [only] names where that is set, until there is no more. */
    suspend fun run(only: Set<Long>?) {
        restored.first { it }
        running.withLock {
            mutableIsRunning.value = true
            try {
                while (true) {
                    val next = mutableDownloads.value.firstOrNull { canGo(it) && (only == null || it.id in only) }
                        ?: break
                    download(next)
                }
            } finally {
                mutableIsRunning.value = false
            }
        }
    }

    /** Has the queue go on whenever the server got another of the files it waits for, and once at first. */
    private suspend fun resumeWhenSent() {
        var couldGo = 0
        places.changes.collect {
            val canGo = mutableDownloads.value.count(::canGo)
            if (canGo > couldGo) workController.resumeIfRequested()
            couldGo = canGo
        }
    }

    private fun canGo(download: LocalDownload): Boolean {
        if (download.state != LocalDownload.State.Queued) return false
        val place = places.chapter(download.entry.type, download.chapter.url)
        return place !is FilePlace.OnServer || place.sender == null
    }

    private suspend fun download(download: LocalDownload) = coroutineScope {
        setState(download.id, LocalDownload.State.Downloading(percent = 0))
        val work = async { bring(download) }
        active = ActiveDownload(download.id, work)
        // Taken out of the queue before there was anything to cancel
        if (mutableDownloads.value.none { it.id == download.id }) work.cancel()
        try {
            val failure = work.await()
            if (failure == null) {
                mutableDownloads.update { current -> current.filterNot { it.id == download.id } }
                val _ = mutableUpdates.tryEmit(
                    download.toStatus().copy(state = EntryDownloadState.DOWNLOADED, persistedContentChanged = true),
                )
            } else {
                setState(download.id, LocalDownload.State.Failed(failure))
            }
        } catch (_: CancellationException) {
            // The queue was stopped; otherwise the chapter was taken out of it, and the next one's turn has come
            if (!isActive) setState(download.id, LocalDownload.State.Queued)
            ensureActive()
        } finally {
            active = null
        }
    }

    /** Returns why the chapter couldn't come; null once it is here. */
    private suspend fun bring(download: LocalDownload): EntryDownloadFailure? = try {
        chapterDownloads.download(download.entry.type, download.chapter.url) { progress ->
            setState(download.id, LocalDownload.State.Downloading((progress.fraction * 100).toInt()))
        }
        null
    } catch (e: ServerFileException) {
        EntryDownloadFailure.Known(e.problem.message)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        EntryDownloadFailure.Raised(e, download.entry.source)
    }

    private fun setState(chapterId: Long, state: LocalDownload.State) {
        val before = mutableDownloads.value
        mutableDownloads.update { current -> current.map { if (it.id == chapterId) it.copy(state = state) else it } }
        if (mutableDownloads.value != before) publish(chapterId)
    }

    private fun publish(chapterId: Long) {
        mutableDownloads.value.firstOrNull { it.id == chapterId }?.let { mutableUpdates.tryEmit(it.toStatus()) }
    }

    private fun isDownloading(download: LocalDownload) = download.state is LocalDownload.State.Downloading

    /** Stores the queue whenever its chapters or their order changed since [before]. */
    private suspend fun store(before: List<Long>) {
        var known = before
        mutableDownloads.map { downloads -> downloads.map { it.id } }.distinctUntilChanged().conflate().collect { now ->
            val left = now.toHashSet()
            val gone = known.filterNot { it in left }
            if (known - gone.toSet() == now) stored.delete(gone) else stored.replace(now)
            known = now
        }
    }

    private suspend fun List<QueuedLocalDownload>.load(): List<LocalDownload> {
        val entries = groupBy { it.profileId }.flatMap { (profileId, downloads) ->
            entryRepository.getEntriesByIds(downloads.map { it.entryId }.distinct(), profileId)
        }.associateBy(Entry::id)
        val chapters = chapterRepository.getChaptersByEntryIdsAwait(entries.keys.toList()).associateBy(EntryChapter::id)
        return mapNotNull { queued ->
            LocalDownload(
                entry = entries[queued.entryId] ?: return@mapNotNull null,
                chapter = chapters[queued.chapterId] ?: return@mapNotNull null,
            )
        }
    }

    private class ActiveDownload(val chapterId: Long, val work: Deferred<*>)
}
