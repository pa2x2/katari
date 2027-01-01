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

/**
 * @param sourceProcessors those that download the entries of a source themselves, by its id; [processors] get the others.
 * @param downloadOwners the entries whose chapters some of a shown entry's are, as [EntryDownloadOwnerResolver] finds
 * them.
 */
internal class EntryDownloadInteractionDispatch(
    private val processors: Map<EntryType, EntryDownloadProcessor>,
    private val optionsProcessors: Map<EntryType, EntryDownloadOptionsProcessor>,
    private val bulkCandidateProcessors: Map<EntryType, EntryBulkDownloadCandidateProcessor>,
    private val sourceProcessors: Map<Long, EntrySourceDownloadProcessor>,
    private val downloadOwners: suspend (Entry, List<EntryChapter>) -> List<EntryDownloadOwner>,
) : EntryDownloadInteraction {
    private val all: List<EntryDownloadProcessor> = processors.values + sourceProcessors.values

    private val paused = MutableStateFlow(false)

    override val changes: Flow<Unit> = all.map { it.changes }.combinedLatestUnit()
    override val isInitializing: Flow<Boolean> = all.map { it.isInitializing }.combinedAny()
    override val isRunning: Flow<Boolean> = all.map { it.isRunning }.combinedAny()
    override val isPaused: Flow<Boolean> = paused.asStateFlow()
    override val queueState: Flow<List<EntryDownloadQueueGroup>> = all.map { it.queueState }.combinedFlatten()

    override fun updates(): Flow<EntryDownloadStatus> {
        return all.map { it.updates() }.merged()
    }

    override fun warnings(): Flow<EntryDownloadWarning> = all.map { it.warnings }.merged()

    override suspend fun hasPendingDownloads(): Boolean = all.any { it.hasPendingDownloads() }

    override suspend fun runDownloadsUntilIdle(only: Set<EntryDownloadIdentity>?) =
        runEntryDownloadQueuesUntilIdle(all, only)

    override fun startDownloads() {
        paused.value = false
        all.forEach { it.startDownloads() }
    }

    override fun pauseDownloads() {
        all.forEach { it.pauseDownloads() }
        paused.value = true
    }

    override fun clearQueue() {
        all.forEach { it.clearQueue() }
        paused.value = false
    }

    override fun invalidateCaches() {
        all.forEach { it.invalidateCache() }
    }

    override fun renameSource(oldSource: UnifiedSource, newSource: UnifiedSource) {
        all.forEach { it.renameSource(oldSource, newSource) }
    }

    override suspend fun renameEntry(entry: Entry, newTitle: String) {
        val processor = processorOf(entry) ?: return
        processor.renameEntry(entry, newTitle)
    }

    override fun reorderQueue(items: List<EntryDownloadQueueItem>) {
        items.byProcessor { processor, itsItems -> processor.reorderQueue(itsItems) }
    }

    override fun reorderSeries(entryType: EntryType, sourceId: Long, entryId: Long, moveToTop: Boolean) {
        requireProcessor(entryType, sourceId).reorderSeries(entryId, moveToTop)
    }

    override fun retryDownloads(items: List<EntryDownloadQueueItem>) {
        items.byProcessor { processor, itsItems ->
            processor.retryDownloads(itsItems.map(EntryDownloadQueueItem::childId))
        }
        paused.value = false
    }

    override fun cancelQueuedDownloads(items: List<EntryDownloadQueueItem>) {
        items.byProcessor { processor, itsItems -> processor.cancelQueuedDownloads(itsItems) }
    }

    override suspend fun queue(entry: Entry, chapters: List<EntryChapter>, autoStart: Boolean) {
        val remaining = chapters.withoutLocked().handToSources(entry) { processor, owner ->
            processor.queue(owner.entry, owner.children, autoStart)
        }
        if (remaining.isNotEmpty()) {
            processors.requireProcessor("download", entry.type).queue(entry, remaining, autoStart)
        }
        if (autoStart) paused.value = false
    }

    override suspend fun download(entry: Entry, chapters: List<EntryChapter>, startNow: Boolean) {
        val remaining = chapters.withoutLocked().handToSources(entry) { processor, owner ->
            processor.download(owner.entry, owner.children, startNow)
        }
        if (remaining.isNotEmpty()) {
            processors.requireProcessor("download", entry.type).download(entry, remaining, startNow)
        }
        paused.value = false
    }

    override suspend fun downloadWithOptions(
        entry: Entry,
        chapters: List<EntryChapter>,
        selection: EntryDownloadOptionSelection,
        startNow: Boolean,
    ) {
        val remaining = chapters.withoutLocked().handToSources(entry) { processor, owner ->
            processor.download(owner.entry, owner.children, startNow)
        }
        if (remaining.isNotEmpty()) {
            optionsProcessors.requireProcessor("download options", entry.type)
                .downloadWithOptions(entry, remaining, selection, startNow)
        }
        paused.value = false
    }

    override fun resolveDownloadOptions(
        context: PlatformContext,
        entry: Entry,
        chapter: EntryChapter,
        selection: EntryDownloadOptionSelection?,
    ): Flow<EntryDownloadOptions>? {
        if (entry.source in sourceProcessors) return null
        val processor = optionsProcessors[entry.type] ?: return null
        return processor.resolveDownloadOptions(context, entry, chapter, selection)
    }

    override suspend fun resolveBulkDownloadCandidatePool(
        entry: Entry,
        candidates: List<EntryChapter>?,
    ): List<EntryChapter> {
        val processor = bulkCandidateProcessors.requireProcessor("bulk download candidates", entry.type)
        // Before a bulk action counts its chapters, so a locked one doesn't take an open one's place
        val pool = processor.resolveBulkDownloadCandidatePool(entry, candidates).withoutLocked()
        val ofSources = HashSet<Long>()
        val remaining = pool.handToSources(entry) { sourceProcessor, owner ->
            sourceProcessor.resolveBulkDownloadCandidatePool(owner.entry, owner.children)
                .mapTo(ofSources, EntryChapter::id)
        }
        if (remaining.size == pool.size) return pool
        val ids = remaining.mapTo(ofSources, EntryChapter::id)
        return pool.filter { it.id in ids }
    }

    override suspend fun delete(entry: Entry, chapters: List<EntryChapter>) {
        val processor = processorOf(entry) ?: return
        processor.delete(entry, chapters)
    }

    override suspend fun cleanup(entry: Entry, chapters: List<EntryChapter>) {
        val processor = processorOf(entry) ?: return
        processor.cleanup(entry, chapters)
    }

    override suspend fun deleteEntryDownloads(entry: Entry): Boolean {
        val processor = processorOf(entry) ?: return false
        return processor.deleteEntryDownloads(entry)
    }

    override fun hasDownloads(entry: Entry): Boolean {
        val processor = processorOf(entry) ?: return false
        return processor.hasDownloads(entry)
    }

    override fun filterWithDownloads(entries: List<Entry>): List<Entry> {
        return entries.groupBy(::processorOf).flatMap { (processor, itsEntries) ->
            processor?.filterWithDownloads(itsEntries).orEmpty()
        }
    }

    override fun getDownloadedChapterIds(entry: Entry, chapters: List<EntryChapter>): Set<Long> {
        val processor = processorOf(entry) ?: return emptySet()
        return processor.getDownloadedChapterIds(entry, chapters)
    }

    override suspend fun moveDownloads(from: Entry, to: Entry, moves: List<EntryChapterMove>) {
        require(from.type == to.type) { "Downloads can't move between entry types" }
        // What one processor stores means nothing to another
        val processor = processorOf(from)?.takeIf { it === processorOf(to) } ?: return
        processor.moveDownloads(from, to, moves)
    }

    override fun getTotalDownloadCount(): Int {
        return all.sumOf { it.getTotalDownloadCount() }
    }

    override fun isDownloaded(entry: Entry, chapter: EntryChapter, skipCache: Boolean): Boolean {
        val processor = processorOf(entry) ?: return false
        return processor.isDownloaded(entry, chapter, skipCache)
    }

    override fun getDownloadSize(entry: Entry, chapter: EntryChapter): Long? =
        processorOf(entry)?.getDownloadSize(entry, chapter)

    override fun getStatus(
        entryType: EntryType,
        chapterId: Long,
        chapterName: String,
        chapterScanlator: String?,
        chapterUrl: String,
        entryTitle: String,
        sourceId: Long,
    ): EntryDownloadStatus {
        val processor = sourceProcessors[sourceId] ?: processors[entryType]
            ?: return EntryDownloadStatus(entryType, chapterId, EntryDownloadState.NOT_DOWNLOADED)
        return processor.getStatus(
            entryType = entryType,
            chapterId = chapterId,
            chapterName = chapterName,
            chapterScanlator = chapterScanlator,
            chapterUrl = chapterUrl,
            entryTitle = entryTitle,
            sourceId = sourceId,
        )
    }

    override fun getStatuses(entry: Entry, chapters: List<EntryChapter>): Map<Long, EntryDownloadStatus> {
        val processor = processorOf(entry)
            ?: return chapters.associate {
                it.id to EntryDownloadStatus(entry.type, it.id, EntryDownloadState.NOT_DOWNLOADED)
            }
        return processor.getStatuses(entry, chapters)
    }

    override fun cancelQueuedDownload(entryType: EntryType, chapterId: Long): EntryDownloadStatus? {
        return processors[entryType]?.cancelQueuedDownload(chapterId)
            ?: sourceProcessors.values.firstNotNullOfOrNull { it.cancelQueuedDownload(chapterId) }
    }

    private fun processorOf(entry: Entry): EntryDownloadProcessor? =
        sourceProcessors[entry.source] ?: processors[entry.type]

    private fun requireProcessor(type: EntryType, sourceId: Long): EntryDownloadProcessor =
        sourceProcessors[sourceId] ?: processors.requireProcessor("download", type)

    private inline fun List<EntryDownloadQueueItem>.byProcessor(
        action: (EntryDownloadProcessor, List<EntryDownloadQueueItem>) -> Unit,
    ) = groupBy {
        requireProcessor(it.entryType, it.sourceId)
    }.forEach { (processor, items) -> action(processor, items) }

    /**
     * Gives those of these chapters of [entry] whose source downloads them itself to it, and returns the others, which
     * the processor of their type takes together.
     */
    private suspend fun List<EntryChapter>.handToSources(
        entry: Entry,
        hand: suspend (EntrySourceDownloadProcessor, EntryDownloadOwner) -> Unit,
    ): List<EntryChapter> {
        if (sourceProcessors.isEmpty() || isEmpty()) return this
        val handed = HashSet<Long>()
        downloadOwners(entry, this).forEach { owner ->
            val processor = sourceProcessors[owner.entry.source] ?: return@forEach
            hand(processor, owner)
            handed += owner.entry.id
        }
        return if (handed.isEmpty()) this else filter { it.entryId !in handed }
    }
}

/** Every way of queuing downloads comes here: a locked chapter can't be downloaded until it opens. */
private fun List<EntryChapter>.withoutLocked(): List<EntryChapter> {
    val now = Clock.System.now().toEpochMilliseconds()
    return filterNot { it.isLockedAt(now) }
}
