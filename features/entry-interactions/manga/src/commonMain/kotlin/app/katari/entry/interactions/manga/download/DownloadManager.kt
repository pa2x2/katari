package app.katari.entry.interactions.manga.download

import app.katari.core.image.decode.isImageFile
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.download.EntryDownloadQueuePolicy
import app.katari.entry.interactions.download.EntryDownloadWorkController
import app.katari.entry.interactions.manga.download.model.DownloadState
import app.katari.entry.interactions.manga.download.model.MangaDownload
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.extension
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import java.util.concurrent.ConcurrentHashMap

/**
 * This class is used to manage chapter downloads in the application. It must be instantiated once
 * and retrieved through dependency injection. You can use this class to queue new chapters or query
 * downloaded chapters.
 */
internal class DownloadManager(
    private val context: PlatformContext,
    private val provider: DownloadProvider,
    private val cache: DownloadCache,
    private val sourceManager: SourceManager,
    private val downloader: Downloader,
    private val pendingDeleter: DownloadPendingDeleter,
    private val workController: EntryDownloadWorkController,
    private val scope: CoroutineScope,
) {

    init {
        scope.launch {
            downloader.awaitInitialized()
            if (queueState.value.isNotEmpty()) workController.resumeIfRequested()
        }
    }

    val isRunning: Boolean
        get() = downloader.isRunning

    val queueState
        get() = downloader.queueState
    val events
        get() = downloader.events

    val isDownloaderRunning
        get() = downloader.isRunningFlow

    /**
     * Tells the downloader to begin downloads, trying every failed one again.
     */
    fun startDownloads() {
        if (downloader.isRunning) return
        startDownloads(queueState.value.map { it.chapter.id })
    }

    /**
     * Tells the downloader to begin downloads, trying those of [chapterIds] that failed again. Other failed downloads
     * stay failed.
     */
    fun startDownloads(chapterIds: Collection<Long>) {
        downloader.requeueFailed(chapterIds)
        if (!downloader.isRunning) {
            // A canceled run can still mark a download as running after it was reset
            queueState.value.filter { it.status == DownloadState.DOWNLOADING }
                .forEach { it.status = DownloadState.QUEUE }
        }
        if (queueState.value.isNotEmpty()) workController.start()
    }

    suspend fun hasPendingDownloads(): Boolean {
        downloader.awaitInitialized()
        return queueState.value.any { it.status == DownloadState.QUEUE }
    }

    suspend fun runDownloadsUntilIdle() {
        downloader.awaitInitialized()
        if (!downloader.start()) return
        try {
            downloader.awaitIdle()
        } catch (error: kotlinx.coroutines.CancellationException) {
            downloader.pause()
            throw error
        }
    }

    /**
     * Tells the downloader to pause downloads.
     */
    fun pauseDownloads() {
        workController.stop()
        downloader.pause()
    }

    /**
     * Empties the download queue.
     */
    fun clearQueue() {
        workController.stop()
        downloader.clearQueue()
    }

    /**
     * Returns the download from queue if the chapter is queued for download
     * else it will return null which means that the chapter is not queued for download
     *
     * @param chapterId the chapter to check.
     */
    fun getQueuedDownloadOrNull(chapterId: Long): MangaDownload? {
        return getQueuedDownloadsByChapterId()[chapterId]
    }

    // Chapter lists look each of their chapters up in the same queue
    @Volatile
    private var queueIndex: QueueIndex? = null

    private class QueueIndex(val queue: List<MangaDownload>, val byChapterId: Map<Long, MangaDownload>)

    /** Returns the queued downloads by chapter id, built once per queue change. */
    fun getQueuedDownloadsByChapterId(): Map<Long, MangaDownload> {
        val queue = queueState.value
        queueIndex?.takeIf { it.queue === queue }?.let { return it.byChapterId }
        return queue.associateBy { it.chapter.id }.also { queueIndex = QueueIndex(queue, it) }
    }

    fun startDownloadsNow(chapterIds: Collection<Long>) {
        downloader.updateQueue { queue ->
            EntryDownloadQueuePolicy.promote(
                queue = queue,
                keys = chapterIds,
                keyOf = { it.chapter.id },
                isActive = { it.status == DownloadState.DOWNLOADING },
            )
        }
        startDownloads(chapterIds)
    }

    /**
     * Reorders the download queue.
     *
     * @param downloads the queue in its new order. Downloads that left the queue since are dropped, and ones
     * that joined it are kept at the end.
     */
    fun reorderQueue(downloads: List<MangaDownload>) {
        downloader.updateQueue { queue ->
            val queueById = queue.associateBy { it.chapter.id }
            val orderedIds = downloads.mapTo(HashSet()) { it.chapter.id }
            downloads.mapNotNull { queueById[it.chapter.id] } + queue.filter { it.chapter.id !in orderedIds }
        }
    }

    fun reorderSeries(entryId: Long, moveToTop: Boolean) {
        downloader.updateQueue { queue ->
            val (series, others) = queue.partition { it.entry.id == entryId }
            if (moveToTop) series + others else others + series
        }
    }

    /**
     * Tells the downloader to enqueue the given list of chapters.
     *
     * @param manga the manga of the chapters.
     * @param chapters the list of chapters to enqueue.
     * @param autoStart whether to start the downloader after enqueing the chapters.
     */
    suspend fun downloadChapters(manga: Entry, chapters: List<EntryChapter>, autoStart: Boolean = true) {
        downloader.queueChapters(manga, chapters, autoStart)
        if (autoStart && queueState.value.isNotEmpty()) {
            if (downloader.isRunning) workController.start() else startDownloads()
        }
    }

    /**
     * Tells the downloader to enqueue the given list of downloads at the start of the queue.
     *
     * @param downloads the list of downloads to enqueue.
     */
    fun addDownloadsToStartOfQueue(downloads: List<MangaDownload>) {
        if (downloads.isEmpty()) return
        downloader.updateQueue { queue ->
            // A chapter already queued keeps its download, which may be running
            val queueById = queue.associateBy { it.chapter.id }
            val chapterIds = downloads.mapTo(HashSet()) { it.chapter.id }
            downloads.map { queueById[it.chapter.id] ?: it } + queue.filter { it.chapter.id !in chapterIds }
        }
        startDownloads()
    }

    /** The page images of a chapter downloaded as a folder, in page order. */
    fun pageFiles(source: UnifiedSource, manga: Entry, chapter: EntryChapter): List<StorageFile> {
        val chapterDir = provider.findChapterDir(
            chapter.name,
            chapter.scanlator,
            chapter.url,
            manga.downloadFolderTitle,
            source,
        )
        val files = chapterDir?.listFiles().orEmpty()
            .filter { it.isFile && isImageFile(it.name) { it.openInputStream() } }

        if (files.isEmpty()) {
            throw Exception(context.stringResource(MR.strings.page_list_empty_error))
        }

        return files.sortedBy { it.name }
    }

    /**
     * Returns true if the chapter is downloaded.
     *
     * @param chapterName the name of the chapter to query.
     * @param chapterScanlator scanlator of the chapter to query
     * @param mangaTitle the title of the manga to query.
     * @param sourceId the id of the source of the chapter.
     * @param skipCache whether to skip the directory cache and check in the filesystem.
     */
    fun isChapterDownloaded(
        chapterName: String,
        chapterScanlator: String?,
        chapterUrl: String,
        mangaTitle: String,
        sourceId: Long,
        skipCache: Boolean = false,
    ): Boolean {
        return cache.isChapterDownloaded(chapterName, chapterScanlator, chapterUrl, mangaTitle, sourceId, skipCache)
    }

    /** Returns the ids of the downloaded chapters among [chapters], all of [manga]. */
    fun getDownloadedChapterIds(chapters: List<EntryChapter>, manga: Entry): Set<Long> {
        return cache.getDownloadedChapterIds(chapters, manga.downloadFolderTitle, manga.source)
    }

    /**
     * Returns the amount of downloaded chapters.
     */
    fun getDownloadCount(): Int {
        return cache.getTotalDownloadCount()
    }

    fun hasDownloads(manga: Entry): Boolean {
        return cache.hasDownloads(manga)
    }

    fun filterWithDownloads(mangas: List<Entry>): List<Entry> {
        return cache.filterWithDownloads(mangas)
    }

    fun cancelQueuedDownloads(downloads: List<MangaDownload>) {
        removeFromDownloadQueue(downloads.map { it.chapter })
    }

    /**
     * Deletes the directories of a list of downloaded chapters.
     *
     * @param chapters the list of chapters to delete.
     * @param entry the manga of the chapters.
     * @param source the source of the chapters.
     */
    suspend fun deleteChapters(chapters: List<EntryChapter>, entry: Entry, source: UnifiedSource) {
        withIOContext {
            if (chapters.isEmpty()) return@withIOContext

            removeFromDownloadQueue(chapters)

            val (mangaDir, chapterDirs) = provider.findChapterDirs(chapters, entry, source)
            chapterDirs.forEach { chapterDir ->
                // Results belong to their download; left behind, they would also keep the entry folder.
                val name = checkNotNull(chapterDir.name) { "Chapter download has no name" }
                (provider.getChapterResultNames(name) + provider.getChapterUnfinishedResultNames(name))
                    .forEach { mangaDir?.findFile(it)?.delete() }
                chapterDir.delete()
            }
            cache.removeChapters(chapters, entry)

            // Delete manga directory if empty
            if (mangaDir?.listFiles()?.isEmpty() == true) {
                val _ = deleteManga(entry, source, removeQueued = false)
            }
        }
    }

    /**
     * Deletes the directory of a downloaded manga.
     *
     * @param manga the manga to delete.
     * @param source the source of the manga.
     * @param removeQueued whether to also remove queued downloads.
     */
    suspend fun deleteManga(manga: Entry, source: UnifiedSource, removeQueued: Boolean = true): Boolean {
        return withIOContext {
            if (removeQueued) {
                downloader.removeFromQueue(manga)
            }
            val entryDirectory = provider.findEntryDir(manga.downloadFolderTitle, source)
            val removed = entryDirectory == null || entryDirectory.delete() || !entryDirectory.exists()
            if (!removed) return@withIOContext false
            cache.removeManga(manga)

            // Delete source directories if empty
            provider.findSourceDirs(source)
                .filter { it.listFiles()?.isEmpty() == true }
                .forEach { it.delete() }
            if (provider.findSourceDirs(source).isEmpty()) {
                cache.removeSource(source)
            }
            true
        }
    }

    private fun removeFromDownloadQueue(chapters: List<EntryChapter>) {
        val wasRunning = downloader.isRunning
        downloader.removeFromQueue(chapters)

        if (wasRunning && queueState.value.isEmpty()) {
            downloader.stop()
        }
    }

    /**
     * Adds a list of chapters to be deleted later.
     *
     * @param chapters the list of chapters to delete.
     * @param manga the manga of the chapters.
     */
    suspend fun enqueueChaptersToDelete(chapters: List<EntryChapter>, manga: Entry) {
        pendingDeleter.addChapters(chapters, manga)
    }

    /**
     * Triggers the execution of the deletion of pending chapters.
     */
    fun deletePendingChapters() {
        scope.launch {
            val pendingChapters = pendingDeleter.getPendingChapters()
            for ((manga, chapters) in pendingChapters) {
                val source = sourceManager.get(manga.source) ?: continue
                deleteChapters(chapters, manga, source)
            }
        }
    }

    /**
     * Renames source download folders. A legacy folder keeps the legacy form, so every source sharing it, renamed
     * together as the sources of one extension are, still finds it.
     *
     * @param oldSource the old source.
     * @param newSource the new source.
     */
    fun renameSource(oldSource: UnifiedSource, newSource: UnifiedSource) {
        val oldNames = provider.getSourceDirNames(oldSource)
        val newNames = provider.getSourceDirNames(newSource)
        renameSourceDir(oldNames.current, newNames.current)
        val oldLegacy = oldNames.legacy
        val newLegacy = newNames.legacy
        if (oldLegacy != null && newLegacy != null) {
            renameSourceDir(oldLegacy, newLegacy)
        }
    }

    private fun renameSourceDir(oldName: String, newName: String) {
        val oldFolder = provider.findSourceDir(oldName) ?: return

        if (oldFolder.name == newName) return

        val folder = readyForRename(oldFolder, newName) ?: return
        if (folder.renameTo(newName) == null) {
            logcat(LogPriority.ERROR) { "Failed to rename source download folder: ${folder.name}" }
        }
    }

    /**
     * Renames manga download folder
     *
     * @param manga the manga
     * @param newTitle the new manga title.
     */
    suspend fun renameManga(manga: Entry, newTitle: String) {
        val source = sourceManager.getOrStub(manga.source)
        val oldFolder = provider.findEntryDir(manga.downloadFolderTitle, source) ?: return
        val newName = provider.getEntryDirName(newTitle)

        if (oldFolder.name == newName) return

        // just to be safe, don't allow downloads for this manga while renaming it
        downloader.removeFromQueue(manga)

        val folder = readyForRename(oldFolder, newName) ?: return
        val renamed = folder.renameTo(newName)
        if (renamed != null) {
            cache.renameManga(manga, renamed, newTitle)
        } else {
            logcat(LogPriority.ERROR) { "Failed to rename manga download folder: ${folder.name}" }
        }
    }

    /**
     * Moves [chapter]'s download stored under the name [former] gives it, the chapter as it was before its name,
     * scanlator or URL changed, to the name it has now, with its results. When it is also downloaded under the new
     * name, as when it was downloaded again after the change, that download stays and the former one is deleted.
     */
    suspend fun moveRenamedChapter(manga: Entry, former: EntryChapter, chapter: EntryChapter) {
        withIOContext {
            val source = sourceManager.getOrStub(manga.source)
            val mangaDir = provider.findEntryDir(manga.downloadFolderTitle, source) ?: return@withIOContext
            val formerDownload = provider.getValidChapterDirNames(former.name, former.scanlator, former.url)
                .firstNotNullOfOrNull(mangaDir::findFile)
                ?: return@withIOContext
            val formerDirName = checkNotNull(formerDownload.chapterDirName) { "Chapter download has no name" }
            val currentNames = provider.getValidChapterDirNames(chapter.name, chapter.scanlator, chapter.url)
            if (formerDownload.name in currentNames) return@withIOContext
            val formerName = checkNotNull(formerDownload.name) { "Chapter download has no name" }
            // Results still being written are made again for the chapter's new name
            provider.getChapterUnfinishedResultNames(formerName).forEach { mangaDir.findFile(it)?.delete() }
            val formerResults = provider.getChapterResultNames(formerName).map(mangaDir::findFile)

            if (currentNames.any { mangaDir.findFile(it) != null }) {
                formerResults.forEach { it?.delete() }
                if (formerDownload.delete()) cache.removeChapterDirs(setOf(formerDirName), manga)
                return@withIOContext
            }

            val dirName = provider.getChapterDirName(chapter.name, chapter.scanlator, chapter.url)
            val name = if (formerDownload.isFile) "$dirName.cbz" else dirName
            val moved = readyForRename(formerDownload, name)?.renameTo(name)
            if (moved == null) {
                logcat(LogPriority.ERROR) { "Failed to move renamed chapter download: ${formerDownload.name}" }
                return@withIOContext
            }
            formerResults.zip(provider.getChapterResultNames(name)).forEach { (result, newName) ->
                result?.renameTo(newName)
            }
            cache.removeChapterDirs(setOf(formerDirName), manga)
            cache.addChapter(dirName, mangaDir, manga)
        }
    }

    /**
     * Returns [folder] ready to be renamed to [newName]: as it is, or moved to a temporary name first when only the
     * capitalization changes, which a storage that ignores case wouldn't take as a rename. Returns `null` when that
     * move fails.
     */
    private fun readyForRename(folder: StorageFile, newName: String): StorageFile? {
        if (!folder.name.equals(newName, ignoreCase = true)) return folder
        return folder.renameTo(newName + Downloader.TMP_DIR_SUFFIX).also { moved ->
            if (moved == null) logcat(LogPriority.ERROR) { "Failed to rename download folder: ${folder.name}" }
        }
    }

    /**
     * Emits a download when it joins the queue and whenever its status changes, including the status it had when it
     * left the queue. A download leaves the queue right after it finishes or is cancelled, which can stop its status
     * from being watched before that last change was seen, so the change is emitted on leaving instead.
     */
    fun statusFlow(): Flow<MangaDownload> = channelFlow {
        val watchers = mutableMapOf<Long, Pair<MangaDownload, Job>>()
        val lastSent = ConcurrentHashMap<Long, DownloadState>()
        queueState.collect { downloads ->
            val current = downloads.mapTo(HashSet()) { it.chapter.id }
            (watchers.keys - current).forEach { chapterId ->
                val (download, watcher) = watchers.remove(chapterId) ?: return@forEach
                watcher.cancelAndJoin()
                if (lastSent.remove(chapterId) != download.status) send(download)
            }
            downloads.filter { it.chapter.id !in watchers }.forEach { download ->
                lastSent[download.chapter.id] = download.status
                send(download)
                val watcher = launch {
                    download.statusFlow.drop(1).collect { status ->
                        lastSent[download.chapter.id] = status
                        send(download)
                    }
                }
                watchers[download.chapter.id] = download to watcher
            }
        }
    }

    fun progressFlow(): Flow<MangaDownload> = queueState
        .flatMapLatest { downloads ->
            downloads
                .map { download ->
                    download.progressFlow.drop(1).map { download }
                }
                .merge()
        }
        .onStart {
            emitAll(
                queueState.value.filter { download -> download.status == DownloadState.DOWNLOADING }
                    .asFlow(),
            )
        }
}
