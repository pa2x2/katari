package app.katari.entry.interactions.download

import app.katari.core.platform.PlatformContext
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

interface EntryDownloadProcessor {
    /**
     * Emits once persisted downloaded content can be read, then whenever it changes, independently of transient
     * queue state. Without the first emission, screens that combine it with their content never show.
     */
    val changes: Flow<Unit>
    val isInitializing: Flow<Boolean>
    val isRunning: Flow<Boolean>

    /**
     * Current immutable queue snapshots. Emit on membership, ordering, status AND progress changes,
     * and provide the current snapshot to new collectors. Use [observeEntryDownloadQueue] to adapt
     * a mutable media queue and its transfer signals without losing progress-only changes.
     */
    val queueState: Flow<List<EntryDownloadQueueGroup>>
    val warnings: Flow<EntryDownloadWarning>
        get() = emptyFlow()

    fun updates(): Flow<EntryDownloadStatus>

    /** Awaits queue restoration, then checks for queued work without retrying failed items. */
    suspend fun hasPendingDownloads(): Boolean

    /**
     * Awaits queue restoration and drains queued work. May run again within the same worker when
     * more work arrives; failed items stay failed until an explicit start requests their retry.
     *
     * @param only the chapter ids it may download, with other queued work left waiting; null for all.
     */
    suspend fun runDownloadsUntilIdle(only: Set<Long>? = null)

    /** Starts the queue, trying every failed download again. */
    fun startDownloads()

    /** Tries those of [chapterIds] that failed again, also while others run; other failed downloads stay failed. */
    fun retryDownloads(chapterIds: Collection<Long>)
    fun pauseDownloads()
    fun clearQueue()
    fun invalidateCache()
    fun renameSource(oldSource: UnifiedSource, newSource: UnifiedSource)
    suspend fun renameEntry(entry: Entry, newTitle: String) = Unit

    /** Reorders pending work without interrupting an unrelated active download. */
    fun reorderQueue(items: List<EntryDownloadQueueItem>)
    fun reorderSeries(entryId: Long, moveToTop: Boolean)

    /** Cancels only the selected work. Pending-item cancellation must not restart active work. */
    fun cancelQueuedDownloads(items: List<EntryDownloadQueueItem>)

    /** Adds work to the queue and starts processing when [autoStart] is true. */
    suspend fun queue(entry: Entry, chapters: List<EntryChapter>, autoStart: Boolean)

    /**
     * Adds work and starts processing it. When [startNow] is true, the new work is promoted ahead of
     * other pending work without interrupting an active download. Those of [chapters] that failed before are tried
     * again, while other failed downloads stay failed.
     */
    suspend fun download(entry: Entry, chapters: List<EntryChapter>, startNow: Boolean)
    suspend fun delete(entry: Entry, chapters: List<EntryChapter>)
    suspend fun cleanup(entry: Entry, chapters: List<EntryChapter>) = delete(entry, chapters)

    /** Returns true only when the owned storage is absent after deletion. */
    suspend fun deleteEntryDownloads(entry: Entry): Boolean

    /** Whether anything of [entry] is stored, downloads of chapters it no longer has included. */
    fun hasDownloads(entry: Entry): Boolean

    /** Returns those of [entries] that [hasDownloads], looking up the downloads once. */
    fun filterWithDownloads(entries: List<Entry>): List<Entry> = entries.filter(::hasDownloads)

    /** Returns the ids of those of [chapters], all of [entry], whose download is stored. */
    fun getDownloadedChapterIds(entry: Entry, chapters: List<EntryChapter>): Set<Long>

    /**
     * Moves the download of each of [moves] from [from] to [to], the same entry where only its chapters changed. A
     * chapter without a download is passed over, and one already downloaded where it moves to keeps that download, with
     * the former one deleted. A download that can't be moved stays where it is.
     */
    suspend fun moveDownloads(from: Entry, to: Entry, moves: List<EntryChapterMove>)

    fun getTotalDownloadCount(): Int
    fun isDownloaded(entry: Entry, chapter: EntryChapter, skipCache: Boolean = false): Boolean

    /** Returns the bytes [chapter]'s download takes, read from the storage; null when it has none. */
    fun getDownloadSize(entry: Entry, chapter: EntryChapter): Long?
    fun getStatus(
        entryType: EntryType,
        chapterId: Long,
        chapterName: String,
        chapterScanlator: String?,
        chapterUrl: String,
        entryTitle: String,
        sourceId: Long,
    ): EntryDownloadStatus

    /** Returns the status of each of [chapters] of [entry] by chapter id, looking up the queue and downloads once. */
    fun getStatuses(entry: Entry, chapters: List<EntryChapter>): Map<Long, EntryDownloadStatus> {
        return chapters.associate { chapter ->
            chapter.id to getStatus(
                entryType = entry.type,
                chapterId = chapter.id,
                chapterName = chapter.name,
                chapterScanlator = chapter.scanlator,
                chapterUrl = chapter.url,
                entryTitle = entry.title,
                sourceId = entry.source,
            )
        }
    }

    fun cancelQueuedDownload(chapterId: Long): EntryDownloadStatus?
}

/**
 * Downloads the entries of one source, of whatever type, in place of the processors of their types: for a source whose
 * files don't come from where it lists them.
 */
interface EntrySourceDownloadProcessor :
    EntryDownloadProcessor,
    EntryBulkDownloadCandidateProcessor

interface EntryDownloadOptionsProcessor {
    suspend fun downloadWithOptions(
        entry: Entry,
        chapters: List<EntryChapter>,
        selection: EntryDownloadOptionSelection,
        startNow: Boolean,
    )

    /**
     * [selection] lists the options for these picks in place of the saved ones; null lists the saved ones. The same
     * options come again as more is known about them, such as their sizes.
     */
    fun resolveDownloadOptions(
        context: PlatformContext,
        entry: Entry,
        chapter: EntryChapter,
        selection: EntryDownloadOptionSelection?,
    ): Flow<EntryDownloadOptions>
}

interface EntryBulkDownloadCandidateProcessor {
    /** Loads media-specific candidates before shared bulk-action selection is applied. */
    suspend fun resolveBulkDownloadCandidatePool(
        entry: Entry,
        candidates: List<EntryChapter>? = null,
    ): List<EntryChapter>
}
