package app.katari.entry.interactions.download

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.runtime.combinedAny
import app.katari.entry.interactions.runtime.combinedFlatten
import app.katari.entry.interactions.runtime.combinedLatestUnit
import app.katari.entry.interactions.runtime.merged
import app.katari.entry.interactions.runtime.requireProcessor
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.isLockedAt
import kotlin.time.Clock

internal class EntryDownloadInteractionDispatch(
    private val processors: Map<EntryType, EntryDownloadProcessor>,
    private val optionsProcessors: Map<EntryType, EntryDownloadOptionsProcessor>,
    private val bulkCandidateProcessors: Map<EntryType, EntryBulkDownloadCandidateProcessor>,
) : EntryDownloadInteraction {
    private val paused = MutableStateFlow(false)

    override val changes: Flow<Unit> = processors.values.map { it.changes }.combinedLatestUnit()
    override val isInitializing: Flow<Boolean> = processors.values.map { it.isInitializing }.combinedAny()
    override val isRunning: Flow<Boolean> = processors.values.map { it.isRunning }.combinedAny()
    override val isPaused: Flow<Boolean> = paused.asStateFlow()
    override val queueState: Flow<List<EntryDownloadQueueGroup>> = processors.values
        .map { it.queueState }
        .combinedFlatten()

    override fun updates(): Flow<EntryDownloadStatus> {
        return processors.values.map { it.updates() }.merged()
    }

    override fun warnings(): Flow<EntryDownloadWarning> = processors.values.map { it.warnings }.merged()

    override suspend fun hasPendingDownloads(): Boolean = processors.values.any { it.hasPendingDownloads() }

    override suspend fun runDownloadsUntilIdle(only: Set<EntryDownloadIdentity>?) =
        runEntryDownloadQueuesUntilIdle(processors.values, only)

    override fun startDownloads() {
        paused.value = false
        processors.values.forEach { it.startDownloads() }
    }

    override fun pauseDownloads() {
        processors.values.forEach { it.pauseDownloads() }
        paused.value = true
    }

    override fun clearQueue() {
        processors.values.forEach { it.clearQueue() }
        paused.value = false
    }

    override fun invalidateCaches() {
        processors.values.forEach { it.invalidateCache() }
    }

    override fun renameSource(oldSource: UnifiedSource, newSource: UnifiedSource) {
        processors.values.forEach { it.renameSource(oldSource, newSource) }
    }

    override suspend fun renameEntry(entry: Entry, newTitle: String) {
        val processor = processors[entry.type] ?: return
        processor.renameEntry(entry, newTitle)
    }

    override fun reorderQueue(items: List<EntryDownloadQueueItem>) {
        items.groupBy { it.entryType }
            .forEach { (type, typedItems) ->
                processors.requireProcessor("download", type).reorderQueue(typedItems)
            }
    }

    override fun reorderSeries(entryType: EntryType, entryId: Long, moveToTop: Boolean) {
        processors.requireProcessor("download", entryType).reorderSeries(entryId, moveToTop)
    }

    override fun retryDownloads(items: List<EntryDownloadQueueItem>) {
        items.groupBy(EntryDownloadQueueItem::entryType)
            .forEach { (type, typedItems) ->
                processors.requireProcessor("download", type)
                    .retryDownloads(typedItems.map(EntryDownloadQueueItem::childId))
            }
        paused.value = false
    }

    override fun cancelQueuedDownloads(items: List<EntryDownloadQueueItem>) {
        items.groupBy { it.entryType }
            .forEach { (type, typedItems) ->
                processors.requireProcessor("download", type).cancelQueuedDownloads(typedItems)
            }
    }

    override suspend fun queue(entry: Entry, chapters: List<EntryChapter>, autoStart: Boolean) {
        val processor = processors.requireProcessor("download", entry.type)
        processor.queue(entry, chapters.withoutLocked(), autoStart)
        if (autoStart) paused.value = false
    }

    override suspend fun download(entry: Entry, chapters: List<EntryChapter>, startNow: Boolean) {
        val processor = processors.requireProcessor("download", entry.type)
        processor.download(entry, chapters.withoutLocked(), startNow)
        paused.value = false
    }

    override suspend fun downloadWithOptions(
        entry: Entry,
        chapters: List<EntryChapter>,
        selection: EntryDownloadOptionSelection,
        startNow: Boolean,
    ) {
        val processor = optionsProcessors.requireProcessor("download options", entry.type)
        processor.downloadWithOptions(entry, chapters.withoutLocked(), selection, startNow)
        paused.value = false
    }

    override suspend fun resolveDownloadOptions(
        context: PlatformContext,
        entry: Entry,
        chapter: EntryChapter,
        selection: EntryDownloadOptionSelection?,
    ): EntryDownloadOptions? {
        val processor = optionsProcessors[entry.type] ?: return null
        return processor.resolveDownloadOptions(context, entry, chapter, selection)
    }

    override suspend fun resolveBulkDownloadCandidatePool(
        entry: Entry,
        candidates: List<EntryChapter>?,
    ): List<EntryChapter> {
        val processor = bulkCandidateProcessors.requireProcessor("bulk download candidates", entry.type)
        // Before a bulk action counts its chapters, so a locked one doesn't take an open one's place
        return processor.resolveBulkDownloadCandidatePool(entry, candidates).withoutLocked()
    }

    override suspend fun delete(entry: Entry, chapters: List<EntryChapter>) {
        val processor = processors[entry.type] ?: return
        processor.delete(entry, chapters)
    }

    override suspend fun cleanup(entry: Entry, chapters: List<EntryChapter>) {
        val processor = processors[entry.type] ?: return
        processor.cleanup(entry, chapters)
    }

    override suspend fun deleteEntryDownloads(entry: Entry): Boolean {
        val processor = processors[entry.type] ?: return false
        return processor.deleteEntryDownloads(entry)
    }

    override fun hasDownloads(entry: Entry): Boolean {
        val processor = processors[entry.type] ?: return false
        return processor.hasDownloads(entry)
    }

    override fun filterWithDownloads(entries: List<Entry>): List<Entry> {
        return entries.groupBy(Entry::type).flatMap { (type, typeEntries) ->
            processors[type]?.filterWithDownloads(typeEntries).orEmpty()
        }
    }

    override fun getDownloadedChapterIds(entry: Entry, chapters: List<EntryChapter>): Set<Long> {
        val processor = processors[entry.type] ?: return emptySet()
        return processor.getDownloadedChapterIds(entry, chapters)
    }

    override suspend fun moveDownloads(from: Entry, to: Entry, moves: List<EntryChapterMove>) {
        require(from.type == to.type) { "Downloads can't move between entry types" }
        processors[from.type]?.moveDownloads(from, to, moves)
    }

    override fun getTotalDownloadCount(): Int {
        return processors.values.sumOf { it.getTotalDownloadCount() }
    }

    override fun isDownloaded(entry: Entry, chapter: EntryChapter, skipCache: Boolean): Boolean {
        val processor = processors[entry.type] ?: return false
        return processor.isDownloaded(entry, chapter, skipCache)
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
        val processor = processors[entryType]
            ?: return EntryDownloadStatus(entryType, chapterId, EntryDownloadState.NOT_DOWNLOADED)
        return processor.getStatus(
            chapterId = chapterId,
            chapterName = chapterName,
            chapterScanlator = chapterScanlator,
            chapterUrl = chapterUrl,
            entryTitle = entryTitle,
            sourceId = sourceId,
        )
    }

    override fun getStatuses(entry: Entry, chapters: List<EntryChapter>): Map<Long, EntryDownloadStatus> {
        val processor = processors[entry.type]
            ?: return chapters.associate {
                it.id to EntryDownloadStatus(entry.type, it.id, EntryDownloadState.NOT_DOWNLOADED)
            }
        return processor.getStatuses(entry, chapters)
    }

    override fun cancelQueuedDownload(entryType: EntryType, chapterId: Long): EntryDownloadStatus? {
        return processors[entryType]?.cancelQueuedDownload(chapterId)
    }
}

/** Every way of queuing downloads comes here: a locked chapter can't be downloaded until it opens. */
private fun List<EntryChapter>.withoutLocked(): List<EntryChapter> {
    val now = Clock.System.now().toEpochMilliseconds()
    return filterNot { it.isLockedAt(now) }
}
