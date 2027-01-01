package app.katari.entry.interactions.book.download

import app.katari.entry.interactions.book.download.model.BookDownload
import app.katari.entry.interactions.book.runtime.requireBook
import app.katari.entry.interactions.download.EntryBulkDownloadCandidateProcessor
import app.katari.entry.interactions.download.EntryChapterMove
import app.katari.entry.interactions.download.EntryDownloadOwnerResolver
import app.katari.entry.interactions.download.EntryDownloadProcessor
import app.katari.entry.interactions.download.EntryDownloadQueueGroup
import app.katari.entry.interactions.download.EntryDownloadQueueItem
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.interactions.download.EntryDownloadStatus
import app.katari.entry.interactions.download.observeEntryDownloadQueue
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import tachiyomi.core.common.storage.totalLength
import tachiyomi.domain.entry.interactor.GetEntryWithChapters
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.source.service.SourceManager

internal class BookDownloadProcessor(
    private val manager: BookDownloadManager,
    private val cache: BookDownloadCache,
    private val mover: BookDownloadMover,
    private val sourceManager: SourceManager,
    private val entryRepository: EntryRepository,
    private val getEntryWithChapters: GetEntryWithChapters,
) : EntryDownloadProcessor,
    EntryBulkDownloadCandidateProcessor {
    private val ownerResolver = EntryDownloadOwnerResolver(entryRepository)

    override val changes: Flow<Unit> = manager.cacheChanges.onStart {
        cache.awaitInitialSnapshot()
        emit(Unit)
    }
    override val isInitializing: Flow<Boolean> = cache.isInitializing
    override val isRunning: Flow<Boolean> = manager.isRunning
    override val queueState: Flow<List<EntryDownloadQueueGroup>> = observeEntryDownloadQueue(
        queue = manager.queueState,
        statusUpdates = manager.statusFlow(),
        progressUpdates = manager.progressFlow(),
    ) { downloads -> downloads.toBookEntryDownloadQueueGroups(sourceManager) }

    override fun updates(): Flow<EntryDownloadStatus> = merge(
        manager.statusFlow().map(BookDownload::toEntryDownloadStatus),
        manager.progressFlow().map(BookDownload::toEntryDownloadStatus),
        manager.cachePackageUpdates.map(BookDownloadPackageUpdate::toEntryDownloadStatus),
    )

    override suspend fun hasPendingDownloads(): Boolean = manager.hasPendingDownloads()

    override suspend fun runDownloadsUntilIdle(only: Set<Long>?) {
        manager.runDownloads(only)
    }

    override fun startDownloads() = manager.startDownloads()

    override fun retryDownloads(chapterIds: Collection<Long>) = manager.startDownloads(chapterIds)

    override fun pauseDownloads() = manager.pauseDownloads()

    override fun clearQueue() = manager.clearQueue()

    override fun invalidateCache() = manager.invalidateCache()

    override fun renameSource(oldSource: UnifiedSource, newSource: UnifiedSource) {
        manager.renameSource(oldSource, newSource)
    }

    override suspend fun renameEntry(entry: Entry, newTitle: String) {
        entry.requireBook()
        manager.renameEntry(entry, newTitle)
    }

    override fun reorderQueue(items: List<EntryDownloadQueueItem>) {
        require(items.all { it.entryType == EntryType.BOOK })
        manager.reorderQueue(
            items.mapNotNull { item -> manager.queueState.value.firstOrNull { it.chapter.id == item.childId } },
        )
    }

    override fun reorderSeries(entryId: Long, moveToTop: Boolean) {
        val (series, others) = manager.queueState.value.partition { it.entry.id == entryId }
        manager.reorderQueue(if (moveToTop) series + others else others + series)
    }

    override fun cancelQueuedDownloads(items: List<EntryDownloadQueueItem>) {
        require(items.all { it.entryType == EntryType.BOOK })
        manager.removeFromQueue(items.map(EntryDownloadQueueItem::childId))
    }

    override suspend fun queue(entry: Entry, chapters: List<EntryChapter>, autoStart: Boolean) {
        entry.requireBook()
        queueByOwner(entry, chapters, autoStart)
    }

    override suspend fun download(entry: Entry, chapters: List<EntryChapter>, startNow: Boolean) {
        entry.requireBook()
        queueByOwner(entry, chapters, autoStart = false)
        if (startNow) {
            manager.startDownloadsNow(chapters.map(EntryChapter::id))
        } else {
            manager.startDownloads(chapters.map(EntryChapter::id))
        }
    }

    override suspend fun resolveBulkDownloadCandidatePool(
        entry: Entry,
        candidates: List<EntryChapter>?,
    ): List<EntryChapter> {
        entry.requireBook()
        return (candidates ?: getEntryWithChapters.awaitChapters(entry))
            .filterNot { isDownloadedByOwner(entry, it) }
    }

    override suspend fun delete(entry: Entry, chapters: List<EntryChapter>) {
        entry.requireBook()
        manager.delete(entry, chapters)
    }

    override suspend fun deleteEntryDownloads(entry: Entry): Boolean {
        entry.requireBook()
        return manager.deleteEntryDownloads(entry)
    }

    override fun hasDownloads(entry: Entry): Boolean {
        entry.requireBook()
        return cache.getDownloadCount(entry) > 0
    }

    override fun getDownloadedChapterIds(entry: Entry, chapters: List<EntryChapter>): Set<Long> {
        entry.requireBook()
        return chapters
            .filter { cache.find(entry.source, it.url, entry.title) != null }
            .mapTo(HashSet(), EntryChapter::id)
    }

    override suspend fun moveDownloads(from: Entry, to: Entry, moves: List<EntryChapterMove>) {
        from.requireBook()
        mover.move(from, to, moves)
    }

    override fun getTotalDownloadCount(): Int = cache.getTotalDownloadCount()

    override fun isDownloaded(entry: Entry, chapter: EntryChapter, skipCache: Boolean): Boolean {
        entry.requireBook()
        if (skipCache) manager.invalidateCache()
        return cache.isDownloaded(BookDownloadPackageKey(entry.source, entry.url, chapter.url))
    }

    override fun getDownloadSize(entry: Entry, chapter: EntryChapter): Long? {
        entry.requireBook()
        return cache.packageDirectory(BookDownloadPackageKey(entry.source, entry.url, chapter.url))?.totalLength()
    }

    override fun getStatus(
        entryType: EntryType,
        chapterId: Long,
        chapterName: String,
        chapterScanlator: String?,
        chapterUrl: String,
        entryTitle: String,
        sourceId: Long,
    ): EntryDownloadStatus = manager.queueState.value
        .firstOrNull { it.chapter.id == chapterId }
        ?.toEntryDownloadStatus()
        ?: EntryDownloadStatus(
            entryType = EntryType.BOOK,
            chapterId = chapterId,
            state = if (cache.find(sourceId, chapterUrl, entryTitle) != null) {
                EntryDownloadState.DOWNLOADED
            } else {
                EntryDownloadState.NOT_DOWNLOADED
            },
        )

    override fun cancelQueuedDownload(chapterId: Long): EntryDownloadStatus? {
        val download = manager.queueState.value.firstOrNull { it.chapter.id == chapterId } ?: return null
        manager.removeFromQueue(listOf(chapterId))
        return download.toEntryDownloadStatus()
    }

    private suspend fun queueByOwner(entry: Entry, chapters: List<EntryChapter>, autoStart: Boolean) {
        val owners = ownerResolver.resolve(entry, chapters)
        owners.forEach { owner ->
            manager.queueBooks(owner.entry, owner.children, autoStart = false)
        }
        if (autoStart && owners.isNotEmpty()) manager.startDownloads()
    }

    private suspend fun isDownloadedByOwner(visibleEntry: Entry, chapter: EntryChapter): Boolean {
        val owner = if (chapter.entryId == visibleEntry.id) {
            visibleEntry
        } else {
            entryRepository.getEntryById(chapter.entryId)
        } ?: return false
        return cache.isDownloaded(BookDownloadPackageKey(owner.source, owner.url, chapter.url))
    }
}

private fun BookDownloadPackageUpdate.toEntryDownloadStatus() = EntryDownloadStatus(
    entryType = EntryType.BOOK,
    chapterId = manifest.childId,
    state = if (downloaded) EntryDownloadState.DOWNLOADED else EntryDownloadState.NOT_DOWNLOADED,
    entryId = manifest.entryId,
    sourceId = manifest.sourceId,
    persistedContentChanged = true,
)
