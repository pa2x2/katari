package app.katari.entry.interactions.manga.download

import app.katari.core.archive.ZipWriter
import app.katari.core.image.decode.imageFileExtension
import app.katari.core.image.decode.imageFileFormat
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.download.EntryDownloadEntryIdentity
import app.katari.entry.interactions.download.EntryDownloadEvent
import app.katari.entry.interactions.download.EntryDownloadFailure
import app.katari.entry.interactions.download.EntryDownloadMessage
import app.katari.entry.interactions.download.EntryDownloadQueuePolicy
import app.katari.entry.interactions.download.EntryDownloadSetting
import app.katari.entry.interactions.manga.download.model.DownloadState
import app.katari.entry.interactions.manga.download.model.MangaDownload
import app.katari.entry.interactions.manga.download.model.MangaDownloadPage
import app.katari.entry.interactions.manga.download.music.ChapterMusicDownload
import app.katari.entry.interactions.manga.download.music.ChapterMusicManifest
import app.katari.entry.interactions.runtime.EntryPageImageCache
import app.katari.platform.presentation.platformPresentation
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.network.ProgressListener
import eu.kanade.tachiyomi.source.entry.EntryImagePage
import eu.kanade.tachiyomi.source.entry.EntryImageSource
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.ResumableEntryImageSource
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import eu.kanade.tachiyomi.source.entry.UnmeteredSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext
import logcat.LogPriority
import nl.adaptivity.xmlutil.serialization.XML
import okhttp3.Response
import okio.buffer
import okio.sink
import tachiyomi.core.common.Constants
import tachiyomi.core.common.preference.SourcePreferenceProfile
import tachiyomi.core.common.storage.MediaScanner
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.StorageFileNames
import tachiyomi.core.common.storage.StorageFileNames.NOMEDIA_FILE
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.core.metadata.comicinfo.COMIC_INFO_FILE
import tachiyomi.core.metadata.comicinfo.ComicInfo
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.entry.adapter.toSEntryChapter
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.nameOf
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

/**
 * This class is the one in charge of downloading chapters.
 *
 * Its queue contains the list of chapters to download.
 */
internal class Downloader(
    private val context: PlatformContext,
    private val provider: DownloadProvider,
    private val cache: DownloadCache,
    private val sourceManager: SourceManager,
    private val pageImageCache: EntryPageImageCache,
    private val mediaScanner: MediaScanner,
    private val downloadPreferences: DownloadPreferences,
    private val xml: XML,
    private val getCategories: GetCategories,
    private val scope: CoroutineScope,
    private val store: DownloadStore,
) {

    /**
     * Queue where active downloads are kept.
     */
    private val _queueState = MutableStateFlow<List<MangaDownload>>(emptyList())
    val queueState = _queueState.asStateFlow()
    private val _events = MutableSharedFlow<EntryDownloadEvent>(replay = 16, extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    // Held by every start and stop, which come from the main thread, the download worker and the download jobs, so
    // a download job's check of the current run can't interleave with another caller's start or stop
    private val runLock = Any()

    @Volatile
    private var downloaderJob: Job? = null

    // The last canceled run, kept so the next run can wait for it to finish
    private var canceledJob: Job? = null
    private val _isRunningFlow = MutableStateFlow(false)
    val isRunningFlow = _isRunningFlow.asStateFlow()

    // Counts retries: a failed download is queued again in place, which the queue's own flow doesn't tell the run
    private val requeues = MutableStateFlow(0)
    private val initialized = CompletableDeferred<Unit>()

    /**
     * Whether the downloader is running.
     */
    val isRunning: Boolean
        get() = downloaderJob?.isActive ?: false

    /**
     * Whether the downloader is paused
     */
    @Volatile
    var isPaused: Boolean = false

    init {
        scope.launch {
            try {
                addAllToQueue(store.restore())
            } finally {
                initialized.complete(Unit)
            }
        }
    }

    /**
     * Starts the downloader. It doesn't do anything if it's already running or there isn't anything
     * to download.
     *
     * @return true if the downloader is started, false otherwise.
     */
    fun start(): Boolean {
        synchronized(runLock) {
            if (isRunning || queueState.value.isEmpty()) {
                return false
            }

            val pending = queueState.value.filter { it.status == DownloadState.QUEUE }
            if (pending.isEmpty()) return false

            isPaused = false

            _isRunningFlow.value = true
            launchDownloaderJob()

            return pending.isNotEmpty()
        }
    }

    /**
     * Queues those of [chapterIds] that failed again. Their pages are asked for anew, as the links of the failed
     * attempt may have expired; the images it saved are kept.
     */
    fun requeueFailed(chapterIds: Collection<Long>) {
        val failed = queueState.value.filter { it.status == DownloadState.ERROR && it.chapter.id in chapterIds }
        if (failed.isEmpty()) return
        failed.forEach { download ->
            download.pages = null
            download.failure = null
            download.status = DownloadState.QUEUE
        }
        requeues.update { it + 1 }
    }

    /**
     * Stops the downloader.
     */
    fun stop(reason: EntryDownloadMessage? = null) {
        synchronized(runLock) {
            cancelDownloaderJob()
            queueState.value
                .filter { it.status == DownloadState.DOWNLOADING }
                .forEach { it.status = DownloadState.ERROR }

            if (reason != null) {
                reportWarning(reason)
                return
            }

            isPaused = false
        }
    }

    // A canceled run's download jobs can still finish or fail after a newer run started, and must not stop that run
    private fun stopIfCurrent(owner: Job) {
        synchronized(runLock) {
            if (downloaderJob === owner && owner.isActive) stop()
        }
    }

    /**
     * Pauses the downloader
     */
    fun pause() {
        synchronized(runLock) {
            cancelDownloaderJob()
            queueState.value
                .filter { it.status == DownloadState.DOWNLOADING }
                .forEach { it.status = DownloadState.QUEUE }
            isPaused = true
        }
    }

    /**
     * Removes everything from the queue.
     */
    fun clearQueue() {
        synchronized(runLock) {
            cancelDownloaderJob()

            internalClearQueue()
        }
    }

    /**
     * Prepares the subscriptions to start downloading.
     */
    private fun launchDownloaderJob() {
        if (isRunning) return

        val previousJob = canceledJob
        // Started only once it is the current run, so its download jobs can tell they still own it
        val job = scope.launch(start = CoroutineStart.LAZY) {
            // Page writes block, so a canceled run can still be writing the pages this one would start on. Not
            // cancelable, so a run canceled while waiting still finishes after the one before it.
            withContext(NonCancellable) { previousJob?.join() }
            val owner = coroutineContext.job
            val activeDownloadsFlow = combine(
                queueState,
                downloadPreferences.parallelSourceLimit.changes(),
                requeues,
            ) { queue, parallelCount, _ -> queue to parallelCount }.transformLatest { (queue, parallelCount) ->
                while (true) {
                    val activeDownloads = queue.asSequence()
                        // Ignore completed downloads, leave them in the queue
                        .filter { it.status.value <= DownloadState.DOWNLOADING.value }
                        .groupBy { it.source }
                        .toList()
                        .take(parallelCount)
                        .map { (_, downloads) -> downloads.first() }
                    emit(activeDownloads)

                    if (activeDownloads.isEmpty()) break
                    // Suspend until a download enters the ERROR state
                    val activeDownloadsErroredFlow =
                        combine(activeDownloads.map(MangaDownload::statusFlow)) { states ->
                            states.contains(DownloadState.ERROR)
                        }.filter { it }
                    activeDownloadsErroredFlow.first()
                }
            }
                .distinctUntilChanged()

            // Use supervisorScope to cancel child jobs when the downloader job is cancelled
            supervisorScope {
                val sourceJobs = mutableMapOf<UnifiedSource, Job>()
                val downloadJobs = ConcurrentHashMap<MangaDownload, Job>()

                // A source runs several of its chapters at once, so a removed one is stopped by itself
                launch {
                    queueState.collect { queue ->
                        downloadJobs.keys.filter { it !in queue }.forEach { downloadJobs.remove(it)?.cancel() }
                    }
                }

                activeDownloadsFlow.collectLatest { activeDownloads ->
                    val activeSources = activeDownloads.map { it.source }
                    val sourceJobsToStop = sourceJobs.filter { it.key !in activeSources }
                    sourceJobsToStop.forEach { (source, job) ->
                        job.cancel()
                        sourceJobs.remove(source)
                    }

                    val sourcesToStart = activeSources.filter { it !in sourceJobs }
                    sourcesToStart.forEach { source ->
                        sourceJobs[source] = launchSourceJob(source, downloadJobs, owner)
                    }
                }
            }
        }
        downloaderJob = job
        job.invokeOnCompletion {
            synchronized(runLock) {
                if (downloaderJob === job) {
                    downloaderJob = null
                    _isRunningFlow.value = false
                }
            }
        }
        job.start()
    }

    /**
     * Downloads the queued chapters of [source] in queue order. They share the source's page slots, and the next
     * chapter starts once every page of the current one has a slot, so slots don't sit idle while a chapter's last
     * pages finish and it's archived.
     */
    private fun CoroutineScope.launchSourceJob(
        source: UnifiedSource,
        downloadJobs: MutableMap<MangaDownload, Job>,
        owner: Job,
    ) = launchIO {
        val slots = Semaphore(downloadPreferences.parallelPageLimit.get())
        while (true) {
            // A canceled job can mark a chapter as downloading after it's been reset, so that counts as waiting too
            val download = combine(queueState, requeues) { queue, _ -> queue }
                .map { queue ->
                    queue.firstOrNull {
                        it.source == source &&
                            (it.status == DownloadState.QUEUE || it.status == DownloadState.DOWNLOADING) &&
                            it !in downloadJobs
                    }
                }
                .filterNotNull()
                .first()
            val pagesStarted = CompletableDeferred<Unit>()
            val job = launchDownloadJob(download, owner, slots, pagesStarted)
            downloadJobs[download] = job
            job.invokeOnCompletion { downloadJobs.remove(download, job) }
            // Removed from the queue before the job was registered, so the removal check above missed it
            if (download !in queueState.value) downloadJobs.remove(download)?.cancel()
            pagesStarted.await()
        }
    }

    // Extensions read logins and API keys from the entry's profile's source preferences, not the active profile's.
    private fun CoroutineScope.launchDownloadJob(
        download: MangaDownload,
        owner: Job,
        slots: Semaphore,
        pagesStarted: CompletableDeferred<Unit>,
    ) = launch(Dispatchers.IO + SourcePreferenceProfile.of(download.entry.profileId)) {
        try {
            downloadChapter(download, slots, pagesStarted)

            // Remove successful download from queue
            if (download.status == DownloadState.DOWNLOADED) {
                removeFromQueue(download)
            }
            if (areAllDownloadsFinished()) {
                stopIfCurrent(owner)
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            logcat(LogPriority.ERROR, e)
            reportError(download, e)
            // Still queued when it failed before its pages, and the queue runner would start it again at once
            download.status = DownloadState.ERROR
            stopIfCurrent(owner)
        } finally {
            // Also when the chapter fails before its pages, so the source moves on to the next one
            pagesStarted.complete(Unit)
        }
    }

    /**
     * Destroys the downloader subscriptions.
     */
    private fun cancelDownloaderJob() {
        downloaderJob?.let { job ->
            job.cancel()
            canceledJob = job
        }
        downloaderJob = null
        _isRunningFlow.value = false
    }

    suspend fun awaitIdle() {
        downloaderJob?.join()
    }

    suspend fun awaitInitialized() {
        initialized.await()
    }

    /**
     * Creates a download object for every chapter and adds them to the downloads queue.
     *
     * @param entry the manga of the chapters to download.
     * @param chapters the list of chapters to download.
     * @param autoStart whether to start the downloader after enqueing the chapters.
     */
    suspend fun queueChapters(entry: Entry, chapters: List<EntryChapter>, autoStart: Boolean) {
        if (chapters.isEmpty()) return

        val source = sourceManager.get(entry.source) ?: return
        val wasEmpty = queueState.value.isEmpty()
        val (entryDir, chapterDirs) = provider.findChapterDirsById(chapters, entry, source) ?: (null to emptyMap())
        val downloadedChapterDirs = chapterDirs.filterValues { it.isValidMangaChapterArtifact() }
        // Download actions are offered by what the cache indexes, so a download found here is one the index missed.
        // Recording it shows the chapter as downloaded instead of leaving the action doing nothing.
        if (entryDir != null) {
            val chapterDirNames = downloadedChapterDirs.values.mapNotNullTo(HashSet()) { it.chapterDirName }
            cache.addChapters(chapterDirNames, entryDir, entry)
        }
        val downloadedChapterIds = downloadedChapterDirs.keys
        val queuedChapterIds = queueState.value.mapTo(HashSet()) { it.chapter.id }
        val chaptersToQueue = chapters.asSequence()
            // Filter out those already downloaded.
            .filter { it.id !in downloadedChapterIds }
            // Add chapters to queue from the start.
            .sortedByDescending { it.sourceOrder }
            // Filter out those already enqueued.
            .filter { it.id !in queuedChapterIds }
            // Create a download for each one.
            .map { MangaDownload(source, entry, it) }
            .toList()

        if (chaptersToQueue.isNotEmpty()) {
            addAllToQueue(chaptersToQueue)

            // Start downloader if needed
            if (autoStart && wasEmpty) {
                val queuedDownloads = queueState.value.count { it.source !is UnmeteredSource }
                val maxDownloadsFromSource = queueState.value
                    .groupBy { it.source }
                    .filterKeys { it !is UnmeteredSource }
                    .maxOfOrNull { it.value.size }
                    ?: 0
                if (
                    queuedDownloads > DOWNLOADS_QUEUED_WARNING_THRESHOLD ||
                    maxDownloadsFromSource > CHAPTERS_PER_SOURCE_QUEUE_WARNING_THRESHOLD
                ) {
                    reportWarning(
                        message = EntryDownloadMessage.Resource(
                            resource = platformPresentation.downloadQueueSizeWarning,
                            args = listOf(context.stringResource(MR.strings.app_name)),
                        ),
                        timeoutMillis = WARNING_NOTIF_TIMEOUT_MS,
                        helpUrl = HELP_WARNING_URL,
                    )
                }
            }
        }
    }

    /**
     * Downloads a chapter.
     *
     * @param download the chapter to be downloaded.
     * @param slots the page download slots of the chapter's source.
     * @param pagesStarted completed once every page has a slot.
     */
    private suspend fun downloadChapter(
        download: MangaDownload,
        slots: Semaphore,
        pagesStarted: CompletableDeferred<Unit>,
    ) {
        val mangaDir = provider.getEntryDir(download.entry.downloadFolderTitle, download.source).getOrElse {
            reportError(download, EntryDownloadFailure.Known(MR.strings.download_notifier_storage_error))
            download.status = DownloadState.ERROR
            return
        }

        val availSpace = mangaDir.availableBytes()
        if (availSpace != -1L && availSpace < MIN_DISK_SPACE) {
            reportError(download, EntryDownloadFailure.Known(MR.strings.download_notifier_insufficient_storage))
            download.status = DownloadState.ERROR
            return
        }

        val chapterDirname = provider.getChapterDirName(
            download.chapter.name,
            download.chapter.scanlator,
            download.chapter.url,
        )

        // Being stopped after the download is published but before it's indexed leaves a finished download on disk
        // that is still queued, and downloading it again would replace it for nothing or, when the archive setting
        // changed meanwhile, save a second copy next to it
        val isPublished = listOf("$chapterDirname.cbz", chapterDirname).any { name ->
            mangaDir.findFile(name)?.isValidMangaChapterArtifact() == true
        }
        if (isPublished) {
            mangaDir.findFile(chapterDirname + TMP_DIR_SUFFIX)?.delete()
            cache.addChapter(chapterDirname, mangaDir, download.entry)
            download.status = DownloadState.DOWNLOADED
            return
        }

        val tmpDir = mangaDir.createDirectory(chapterDirname + TMP_DIR_SUFFIX) ?: run {
            reportError(download, EntryDownloadFailure.Known(MR.strings.download_notifier_storage_error))
            download.status = DownloadState.ERROR
            return
        }

        try {
            // If the page list already exists, start from the file
            val pageList = download.pages ?: run {
                // Otherwise, pull page list from network and add them to download object
                val media = download.source.getMedia(download.chapter.toSEntryChapter())
                if (media is EntryMedia.ImagePages && media.pages.isEmpty()) {
                    throw Exception(context.stringResource(MR.strings.page_list_empty_error))
                }
                val chapter = media as? EntryMedia.ImagePages
                    ?: error("Source ${download.source.name} did not return image pages")
                // Don't trust index from source
                val reIndexedPages = chapter.pages.mapIndexed { index, page ->
                    MangaDownloadPage(
                        index,
                        page.url,
                        page.imageUrl,
                        page.musicKey,
                    )
                }
                download.pages = reIndexedPages
                reIndexedPages
            }

            download.status = DownloadState.DOWNLOADING

            // Start downloading images, consider we may have downloaded images already
            coroutineScope {
                pageList.forEach { page ->
                    slots.acquire()
                    // Released on completion, since a page canceled before it starts never runs its body
                    launch(Dispatchers.IO) {
                        getOrDownloadImage(page, download, tmpDir)
                    }.invokeOnCompletion { slots.release() }
                }
                pagesStarted.complete(Unit)
            }

            // Do after download completes

            if (!isDownloadSuccessful(download, tmpDir)) {
                download.status = DownloadState.ERROR
                return
            }

            ChapterMusicDownload.write(
                pages = pageList,
                pageName = { page -> pageFileName(page, download) },
                source = download.source.requireEntryImageSource(),
                dir = tmpDir,
            )

            createComicInfoFile(
                tmpDir,
                download.entry,
                download.chapter,
                download.source,
            )

            if (downloadPreferences.saveChaptersAsCBZ.get()) {
                archiveChapter(mangaDir, chapterDirname, tmpDir)
            } else {
                mediaScanner.exclude(tmpDir)
                publishChapterDirectory(mangaDir, chapterDirname, tmpDir, download)
            }
            cache.addChapter(chapterDirname, mangaDir, download.entry)

            download.status = DownloadState.DOWNLOADED
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            // If the page list threw, it will resume here
            logcat(LogPriority.ERROR, error)
            reportError(download, error)
            download.status = DownloadState.ERROR
        }
    }

    /**
     * Gets the image from the filesystem if it exists or downloads it otherwise.
     *
     * @param page the page to download.
     * @param download the download of the page.
     * @param tmpDir the temporary directory of the download.
     */
    private suspend fun getOrDownloadImage(page: MangaDownloadPage, download: MangaDownload, tmpDir: StorageFile) {
        if (page.imageUrl == null) {
            page.imageUrl = download.source.requireEntryImageSource().getImageUrl(page.toEntryImagePage())
        }

        val filename = pageFileName(page, download)

        // Try to find the image file
        val imageFile = tmpDir.listFiles()?.firstOrNull {
            isDownloadedPageImage(it.name ?: return@firstOrNull false, filename)
        }

        try {
            // If the image is already downloaded, do nothing. Otherwise download from network
            val file = when {
                imageFile != null -> imageFile
                pageImageCache.isImageInCache(
                    page.imageUrl!!,
                ) -> copyImageFromCache(pageImageCache.getImageFile(page.imageUrl!!), tmpDir, filename)

                else -> downloadImage(page, download.source.requireEntryImageSource(), tmpDir, filename)
            }

            // When the page is ready, set progress (just in case) and mark it downloaded
            page.progress = 100
            page.isDownloaded = true
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            // A cancelled image call fails its read with an IOException
            currentCoroutineContext().ensureActive()
            // Leave this page undownloaded and go on with the remaining ones
            page.progress = 0
            logcat(LogPriority.ERROR, e) { "Failed to download page ${page.number} of ${download.chapter.name}" }
            reportError(download, e)
        }
    }

    /** The name of [page]'s image file without its extension, zero-padded so the files sort in reading order. */
    private fun pageFileName(page: MangaDownloadPage, download: MangaDownload): String {
        val digitCount = (download.pages?.size ?: 0).toString().length.coerceAtLeast(3)
        return "%0${digitCount}d".format(Locale.ENGLISH, page.number)
    }

    private fun reportError(download: MangaDownload, error: Throwable) =
        reportError(download, EntryDownloadFailure.Raised(error, download.entry.source))

    private fun reportError(download: MangaDownload, failure: EntryDownloadFailure) {
        download.failure = failure
        _events.tryEmit(
            EntryDownloadEvent.Error(
                entryType = EntryType.MANGA,
                entryIdentity = EntryDownloadEntryIdentity.from(download.entry),
                title = download.entry.title,
                subtitle = download.entry.nameOf(download.chapter),
                failure = failure,
            ),
        )
    }

    private fun reportWarning(
        message: EntryDownloadMessage,
        timeoutMillis: Long? = null,
        helpUrl: String? = null,
    ) {
        _events.tryEmit(EntryDownloadEvent.Warning(message, timeoutMillis, helpUrl))
    }

    /**
     * Downloads the image from network to a file in tmpDir.
     *
     * @param page the page to download.
     * @param source the source of the page.
     * @param tmpDir the temporary directory of the download.
     * @param filename the filename of the image.
     */
    private suspend fun downloadImage(
        page: MangaDownloadPage,
        source: EntryImageSource,
        tmpDir: StorageFile,
        filename: String,
    ): StorageFile {
        page.progress = 0
        return flow {
            val file = tmpDir.findFile("$filename.tmp")
                ?: tmpDir.createFile("$filename.tmp")!!

            val published = try {
                source.getImageForDownload(page.toEntryImagePage(), page, file).let { download ->
                    download.response.use { response ->
                        file.openOutputStream(download.appendToExistingFile).use { output ->
                            output.sink().buffer().use { sink ->
                                response.body.source().use { source ->
                                    sink.writeAll(source)
                                    sink.flush()
                                }
                            }
                        }
                        val extension = getImageExtension(response, file)
                        // A file left under its temporary name fails the check that every page was downloaded
                        file.renameTo("$filename.$extension") ?: file
                    }
                }
            } catch (e: HttpException) {
                if (e.code == 416) {
                    file.delete()
                }
                throw e
            }
            emit(published)
        }
            // Retry 3 times, waiting 2, 4 and 8 seconds between attempts.
            .retryWhen { _, attempt ->
                if (attempt < 3) {
                    delay((2L shl attempt.toInt()).seconds)
                    true
                } else {
                    false
                }
            }
            .first()
    }

    /**
     * Copies the image from cache to file in tmpDir.
     *
     * @param cacheFile the file from cache.
     * @param tmpDir the temporary directory of the download.
     * @param filename the filename of the image.
     */
    private fun copyImageFromCache(cacheFile: File, tmpDir: StorageFile, filename: String): StorageFile {
        // Delete temp file if it exists
        tmpDir.findFile("$filename.tmp")?.delete()
        val tmpFile = tmpDir.createFile("$filename.tmp")!!
        cacheFile.inputStream().use { input ->
            tmpFile.openOutputStream().use { output ->
                input.copyTo(output)
            }
        }
        val extension = cacheFile.inputStream().use(::imageFileFormat)?.fileExtension ?: return tmpFile
        val renamed = tmpFile.renameTo("$filename.$extension") ?: tmpFile
        cacheFile.delete()
        return renamed
    }

    /**
     * Returns the extension of the downloaded image from the network response, or if it's null,
     * analyze the file. If everything fails, assume it's a jpg.
     *
     * @param response the network response of the image.
     * @param file the file where the image is already downloaded.
     */
    private fun getImageExtension(response: Response, file: StorageFile): String {
        val mime = response.body.contentType()?.run { if (type == "image") "image/$subtype" else null }
        return imageFileExtension(mime) { file.openInputStream() }
    }

    private fun UnifiedSource.requireEntryImageSource(): EntryImageSource =
        this as? EntryImageSource
            ?: error("Source $name does not support direct image downloads")

    /**
     * Checks if the download was successful.
     *
     * @param download the download to check.
     * @param tmpDir the directory where the download is currently stored.
     */
    private fun isDownloadSuccessful(
        download: MangaDownload,
        tmpDir: StorageFile,
    ): Boolean {
        // Page list hasn't been initialized
        val downloadPageCount = download.pages?.size ?: return false

        // Ensure that all pages have been downloaded
        if (download.downloadedImages != downloadPageCount) {
            return false
        }

        // Ensure that the chapter folder has all the pages
        val downloadedImagesCount = tmpDir.listFiles().orEmpty().count {
            val fileName = it.name.orEmpty()
            when {
                fileName in listOf(COMIC_INFO_FILE, NOMEDIA_FILE) -> false
                ChapterMusicManifest.isChapterMusicFile(fileName) -> false
                fileName.endsWith(".tmp") -> false
                // Only count the first split page and not the others
                fileName.contains("__") && !fileName.substringAfter("__").startsWith("001.") -> false
                else -> true
            }
        }
        return downloadedImagesCount == downloadPageCount
    }

    /**
     * Checks if the file name matches a downloaded page image.
     *
     * @param fileName Name of the file to check
     * @param pagePrefix Expected page prefix (e.g., "001")
     */
    private fun isDownloadedPageImage(fileName: String, pagePrefix: String): Boolean =
        !fileName.endsWith(".tmp") && (
            fileName.startsWith("$pagePrefix.") ||
                fileName.startsWith("${pagePrefix}__001.")
            )

    /**
     * Archive the chapter pages as a CBZ.
     */
    private fun archiveChapter(
        mangaDir: StorageFile,
        dirname: String,
        tmpDir: StorageFile,
    ) {
        val finalName = "$dirname.cbz"
        val stagingName = finalName + TMP_DIR_SUFFIX
        val backupName = finalName + PUBLISH_BACKUP_SUFFIX
        recoverPublicationBackup(mangaDir, finalName)
        mangaDir.findFile(stagingName)?.delete()
        val zip = mangaDir.createFile(stagingName) ?: error("Failed to create temporary chapter archive")
        // In name order, as a listing's order differs between storages
        ZipWriter(zip).use { writer ->
            tmpDir.listFiles()?.sortedBy { it.name }?.forEach(writer::write)
        }
        check(zip.length() != 0L) { "Temporary chapter archive is empty" }
        val existing = mangaDir.findFile(finalName)
        if (existing != null && existing.renameTo(backupName) == null) {
            error("Failed to preserve existing chapter archive")
        }
        if (zip.renameTo(finalName) == null) {
            mangaDir.findFile(backupName)?.renameTo(finalName)
            error("Failed to publish chapter archive")
        }
        val published = mangaDir.findFile(finalName)
        if (published == null || !published.isFile || published.length() == 0L) {
            published?.delete()
            mangaDir.findFile(backupName)?.renameTo(finalName)
            error("Published chapter archive failed validation")
        }
        mangaDir.findFile(backupName)?.delete()
        tmpDir.delete()
    }

    private fun publishChapterDirectory(
        mangaDir: StorageFile,
        dirname: String,
        tmpDir: StorageFile,
        download: MangaDownload,
    ) {
        check(isDownloadSuccessful(download, tmpDir)) { "Temporary chapter directory failed validation" }
        val backupName = dirname + PUBLISH_BACKUP_SUFFIX
        recoverPublicationBackup(mangaDir, dirname)
        val existing = mangaDir.findFile(dirname)
        if (existing != null && existing.renameTo(backupName) == null) {
            error("Failed to preserve existing chapter directory")
        }
        if (tmpDir.renameTo(dirname) == null) {
            mangaDir.findFile(backupName)?.renameTo(dirname)
            error("Failed to publish chapter directory")
        }
        val published = mangaDir.findFile(dirname)
        if (published == null || !published.isDirectory || !isDownloadSuccessful(download, published)) {
            published?.delete()
            mangaDir.findFile(backupName)?.renameTo(dirname)
            error("Published chapter directory failed validation")
        }
        mangaDir.findFile(backupName)?.delete()
    }

    private fun recoverPublicationBackup(mangaDir: StorageFile, finalName: String) {
        val backup = mangaDir.findFile(finalName + PUBLISH_BACKUP_SUFFIX) ?: return
        val published = mangaDir.findFile(finalName)
        if (published?.isValidMangaChapterArtifact() == true) {
            backup.delete()
            return
        }
        published?.delete()
        backup.renameTo(finalName)
    }

    /**
     * Creates a ComicInfo.xml file inside the given directory.
     */
    private suspend fun createComicInfoFile(
        dir: StorageFile,
        entry: Entry,
        chapter: EntryChapter,
        source: UnifiedSource,
    ) {
        val categories = getCategories.await(entry.id, entry.profileId)
            .map { it.name.trim() }
            .takeUnless { it.isEmpty() }
        val comicInfo = createComicInfo(
            entry,
            chapter,
            categories,
            source,
        )

        // Remove the old file
        dir.findFile(COMIC_INFO_FILE)?.delete()
        dir.createFile(COMIC_INFO_FILE)!!.openOutputStream().use {
            val comicInfoString = xml.encodeToString(ComicInfo.serializer(), comicInfo)
            it.write(comicInfoString.toByteArray())
        }
    }

    /**
     * Returns true if all the queued downloads are in DOWNLOADED or ERROR state.
     */
    private fun areAllDownloadsFinished(): Boolean {
        return queueState.value.none { it.status.value <= DownloadState.DOWNLOADING.value }
    }

    private fun addAllToQueue(downloads: List<MangaDownload>) {
        _queueState.update { queue ->
            // Callers filter against an earlier queue, so a chapter may have been queued in the meantime
            val queuedIds = queue.mapTo(HashSet()) { it.chapter.id }
            val toAdd = downloads.filter { it.chapter.id !in queuedIds }.distinctBy { it.chapter.id }
            toAdd.forEach { download ->
                download.status = DownloadState.QUEUE
            }
            store.addAll(toAdd)
            queue + toAdd
        }
    }

    private fun removeFromQueue(download: MangaDownload) {
        _queueState.update {
            store.remove(download)
            if (download.status == DownloadState.DOWNLOADING || download.status == DownloadState.QUEUE) {
                download.status = DownloadState.NOT_DOWNLOADED
            }
            it - download
        }
    }

    private inline fun removeFromQueueIf(predicate: (MangaDownload) -> Boolean) {
        _queueState.update { queue ->
            val downloads = queue.filter { predicate(it) }
            store.removeAll(downloads)
            downloads.forEach { download ->
                if (download.status == DownloadState.DOWNLOADING || download.status == DownloadState.QUEUE) {
                    download.status = DownloadState.NOT_DOWNLOADED
                }
            }
            queue - downloads
        }
    }

    fun removeFromQueue(chapters: List<EntryChapter>) {
        val chapterIds = chapters.map { it.id }
        removeFromQueueIf { it.chapter.id in chapterIds }
    }

    fun removeFromQueue(manga: Entry) {
        removeFromQueueIf { it.entry.id == manga.id }
    }

    private fun internalClearQueue() {
        _queueState.update {
            it.forEach { download ->
                if (download.status == DownloadState.DOWNLOADING || download.status == DownloadState.QUEUE) {
                    download.status = DownloadState.NOT_DOWNLOADED
                }
            }
            store.clear()
            emptyList()
        }
    }

    /**
     * Replaces the queue with [transform] applied to the current queue, so downloads queued or removed meanwhile
     * aren't lost to a stale copy of it. Active downloads stay ahead of the result and can't be removed by it.
     */
    fun updateQueue(transform: (List<MangaDownload>) -> List<MangaDownload>) {
        _queueState.update { queue ->
            val downloads = EntryDownloadQueuePolicy.reorderPending(
                queue = queue,
                requested = transform(queue).distinctBy { it.chapter.id },
                keyOf = { it.chapter.id },
                isActive = { it.status == DownloadState.DOWNLOADING },
            )
            val keptIds = downloads.mapTo(HashSet()) { it.chapter.id }
            queue.forEach { download ->
                if (download.chapter.id !in keptIds && download.status == DownloadState.QUEUE) {
                    download.status = DownloadState.NOT_DOWNLOADED
                }
            }
            val queuedIds = queue.mapTo(HashSet()) { it.chapter.id }
            downloads.forEach { download ->
                if (download.chapter.id !in queuedIds) download.status = DownloadState.QUEUE
            }
            store.clear()
            store.addAll(downloads)
            downloads
        }
        if (queueState.value.isEmpty()) stop()
    }

    companion object {
        /** The download settings this downloader reads, so the settings screen offers them. */
        val settings: Set<EntryDownloadSetting> = setOf(
            EntryDownloadSetting.ARCHIVE_PACKAGING,
            EntryDownloadSetting.PARALLEL_SOURCE_TRANSFERS,
            EntryDownloadSetting.PARALLEL_ITEM_TRANSFERS,
        )

        const val TMP_DIR_SUFFIX = "_tmp"
        const val PUBLISH_BACKUP_SUFFIX = ".bak_tmp"
        const val WARNING_NOTIF_TIMEOUT_MS = 30_000L
        const val CHAPTERS_PER_SOURCE_QUEUE_WARNING_THRESHOLD = 15
        private const val HELP_WARNING_URL = "${Constants.URL_DOCS}library-updates/#large-updates"
        private const val DOWNLOADS_QUEUED_WARNING_THRESHOLD = 30
    }
}

internal class ImageDownloadResponse(
    val response: Response,
    val appendToExistingFile: Boolean,
)

internal suspend fun EntryImageSource.getImageForDownload(
    page: EntryImagePage,
    progress: ProgressListener,
    partialFile: StorageFile,
): ImageDownloadResponse {
    val resumableSource = this as? ResumableEntryImageSource
    val response = if (resumableSource != null) {
        resumableSource.getImage(page, progress, partialFile.length())
    } else {
        getImage(page, progress)
    }
    return ImageDownloadResponse(
        response = response,
        appendToExistingFile = resumableSource != null && response.code == 206,
    )
}

// Arbitrary minimum required space to start a download: 200 MB
private const val MIN_DISK_SPACE = 200L * 1024 * 1024
