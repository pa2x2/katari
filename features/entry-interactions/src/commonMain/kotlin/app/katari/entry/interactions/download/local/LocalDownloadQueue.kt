package app.katari.entry.interactions.download.local

import app.katari.core.metro.AppCoroutineScope
import app.katari.entry.interactions.download.EntryDownloadFailure
import app.katari.entry.interactions.download.EntryDownloadQueuePolicy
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
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.repository.LocalDownloadQueueRepository
import tachiyomi.source.local.download.LocalChapterDownloads
import tachiyomi.source.local.server.FilePlace
import tachiyomi.source.local.server.LocalTitlePlaces
import tachiyomi.source.local.server.ServerFileException
import tachiyomi.source.local.server.ServerFileProblem
import tachiyomi.source.local.server.ServerTitles

/**
 * The chapters of local titles that are to come from the server, one after the other: those that were asked for, and
 * those of titles that keep all their files here. One that came leaves it, and one its device is still sending waits for
 * that. Once the server can't be reached, all wait until it was or the person asks for one again.
 */
@Inject
@SingleIn(AppScope::class)
internal class LocalDownloadQueue(
    private val chapterDownloads: LocalChapterDownloads,
    private val stored: LocalDownloadQueueRepository,
    private val loader: LocalDownloadLoader,
    private val kept: KeptTitleChapters,
    private val workController: EntryDownloadWorkController,
    private val places: LocalTitlePlaces,
    private val server: ServerTitles,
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

    @Volatile
    private var isServerAway = false

    init {
        scope.launch {
            val before = stored.getAll()
            val downloads = loader.load(before)
            mutableDownloads.update { current ->
                val added = current.mapTo(HashSet()) { it.id }
                downloads.filterNot { it.id in added } + current
            }
            restored.value = true
            launch { resumeWhenSent() }
            launch { retryWhenReached() }
            launch { kept.missing.collect { chapters -> if (add(chapters)) workController.resumeIfRequested() } }
            store(before.map { it.chapterId })
        }
    }

    /** Returns whether any of [downloads] wasn't in the queue yet. */
    fun add(downloads: List<LocalDownload>): Boolean {
        val queued = mutableDownloads.value.mapTo(HashSet()) { it.id }
        mutableDownloads.update { current ->
            val ids = current.mapTo(HashSet()) { it.id }
            current + downloads.filterNot { it.id in ids }
        }
        downloads.forEach { publish(it.id) }
        return downloads.any { it.id !in queued }
    }

    /** Starts the queue, trying those of [chapterIds] that failed again, all of them for null. */
    fun start(chapterIds: Collection<Long>? = null) {
        val retried = mutableDownloads.value.filter {
            it.state is LocalDownload.State.Failed && (chapterIds == null || it.id in chapterIds)
        }
        isServerAway = false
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
        var couldGo = emptySet<Long>()
        places.changes.collect {
            val canGo = mutableDownloads.value.filter(::canGo).mapTo(HashSet()) { it.id }
            if (!couldGo.containsAll(canGo)) workController.resumeIfRequested()
            couldGo = canGo
        }
    }

    private suspend fun retryWhenReached() = server.reached.collect {
        if (!isServerAway) return@collect
        isServerAway = false
        mutableDownloads.value.filter { (it.state as? LocalDownload.State.Failed)?.wasServerAway == true }
            .forEach { setState(it.id, LocalDownload.State.Queued) }
        if (mutableDownloads.value.any(::canGo)) workController.resumeIfRequested()
    }

    private fun canGo(download: LocalDownload): Boolean {
        if (isServerAway || download.state != LocalDownload.State.Queued) return false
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
            val failed = work.await()
            if (failed == null) {
                mutableDownloads.update { current -> current.filterNot { it.id == download.id } }
                val state = places.downloadState(download.entry.type, download.chapter.url)
                val _ = mutableUpdates.tryEmit(
                    download.toStatus().copy(state = state, persistedContentChanged = true),
                )
            } else {
                isServerAway = failed.wasServerAway
                setState(download.id, failed)
            }
        } catch (_: CancellationException) {
            // The queue was stopped; otherwise the chapter was taken out of it, and the next one's turn has come
            if (!isActive) setState(download.id, LocalDownload.State.Queued)
            ensureActive()
        } finally {
            active = null
        }
    }

    /** Returns null once the chapter is here. */
    private suspend fun bring(download: LocalDownload): LocalDownload.State.Failed? = try {
        chapterDownloads.download(download.entry.type, download.chapter.url) { progress ->
            setState(download.id, LocalDownload.State.Downloading((progress.fraction * 100).toInt()))
        }
        null
    } catch (e: ServerFileException) {
        logcat(LogPriority.WARN, e) { "A chapter of a local title couldn't be downloaded" }
        LocalDownload.State.Failed(
            EntryDownloadFailure.Known(e.problem.message),
            wasServerAway = e.problem == ServerFileProblem.SERVER_UNREACHABLE,
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        LocalDownload.State.Failed(EntryDownloadFailure.Raised(e, download.entry.source))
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

    private class ActiveDownload(val chapterId: Long, val work: Deferred<*>)
}
