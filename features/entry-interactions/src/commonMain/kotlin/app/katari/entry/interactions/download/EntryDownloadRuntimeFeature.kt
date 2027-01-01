package app.katari.entry.interactions.download

import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository

internal interface EntryDownloadRuntimeCoordinator : EntryDownloadRuntimeFeature {
    fun warnings(): Flow<EntryDownloadWarning>

    suspend fun hasPendingDownloads(): Boolean

    /** @param only the downloads it may take, with others left queued; null for all. */
    suspend fun runDownloadsUntilIdle(only: Set<EntryDownloadIdentity>?)

    /** The queue as the downloaders have it, which [state] may be a moment behind. */
    suspend fun queuedNow(): List<EntryDownloadQueueItem>
}

internal class DefaultEntryDownloadRuntimeFeature(
    private val applicableTypes: Set<EntryType>,
    private val interaction: EntryDownloadInteraction,
    private val conditions: EntryDownloadConditions,
    private val chapterRepository: EntryChapterRepository,
    private val scope: CoroutineScope,
) : EntryDownloadRuntimeCoordinator {
    override val changes: Flow<Unit> = interaction.changes

    override val state: Flow<EntryDownloadRuntimeState> = combine(
        interaction.queueState,
        interaction.isInitializing,
        interaction.isRunning,
        interaction.isPaused,
        combine(conditions.requested, conditions.hold, ::Pair),
    ) { queue, isInitializing, isRunning, isPaused, (isRequested, hold) ->
        EntryDownloadRuntimeState(
            queue = queue.filter { it.entryType in applicableTypes },
            isInitializing = isInitializing && applicableTypes.isNotEmpty(),
            isRunning = isRunning && applicableTypes.isNotEmpty(),
            isPaused = isPaused && applicableTypes.isNotEmpty(),
            isRequested = isRequested,
            hold = hold,
        )
    }.shareIn(
        scope,
        SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000, replayExpirationMillis = 0),
        replay = 1,
    )

    override fun isApplicable(type: EntryType): Boolean = type in applicableTypes

    override fun statusUpdates(): Flow<EntryDownloadStatus> = interaction.updates()
        .filter { isApplicable(it.entryType) }

    override fun start() {
        if (applicableTypes.isNotEmpty()) interaction.startDownloads()
    }

    override fun pause() {
        if (applicableTypes.isNotEmpty()) interaction.pauseDownloads()
    }

    override fun allowAnyNetworkForQueue() {
        scope.launch { conditions.allowAnyNetwork(queuedNow().map(EntryDownloadQueueItem::identity)) }
    }

    override fun clearQueue() {
        if (applicableTypes.isEmpty()) return
        interaction.clearQueue()
        conditions.forgetStop()
    }

    override fun reorderQueue(items: List<EntryDownloadQueueItem>) {
        interaction.reorderQueue(items.filter { isApplicable(it.entryType) })
    }

    override fun reorderEntry(type: EntryType, sourceId: Long, entryId: Long, moveToTop: Boolean) {
        if (isApplicable(type)) interaction.reorderSeries(type, sourceId, entryId, moveToTop)
    }

    override fun retry(items: List<EntryDownloadQueueItem>) {
        interaction.retryDownloads(items.filter { isApplicable(it.entryType) })
    }

    override fun cancelQueued(items: List<EntryDownloadQueueItem>) {
        interaction.cancelQueuedDownloads(items.filter { isApplicable(it.entryType) })
        forgetStopOfEmptyQueue()
    }

    override fun cancelQueued(type: EntryType, childId: Long): EntryDownloadStatus? {
        if (!isApplicable(type)) return null
        return interaction.cancelQueuedDownload(type, childId)?.also { forgetStopOfEmptyQueue() }
    }

    private fun forgetStopOfEmptyQueue() {
        scope.launch {
            // One that is still being restored is empty as well
            if (!interaction.isInitializing.first() && queuedNow().isEmpty()) conditions.forgetStop()
        }
    }

    override suspend fun downloadCounts(entries: List<Entry>): Map<Long, Int> {
        val withDownloads = interaction.filterWithDownloads(entries.filter { isApplicable(it.type) })
        if (withDownloads.isEmpty()) return emptyMap()
        val chaptersByEntryId = chapterRepository.getChaptersByEntryIdsAwait(withDownloads.map(Entry::id))
            .groupBy(EntryChapter::entryId)
        return withDownloads.associate { entry ->
            entry.id to interaction.getDownloadedChapterIds(entry, chaptersByEntryId[entry.id].orEmpty()).size
        }
    }

    override fun totalDownloadCount(): Int = interaction.getTotalDownloadCount()

    override fun isDownloaded(entry: Entry, chapter: EntryChapter, skipCache: Boolean): Boolean {
        if (!isApplicable(entry.type)) return false
        return interaction.isDownloaded(entry, chapter, skipCache)
    }

    override suspend fun downloadSize(entry: Entry, chapter: EntryChapter): Long? {
        if (!isDownloaded(entry, chapter)) return null
        return withIOContext { interaction.getDownloadSize(entry, chapter) }
    }

    override fun status(
        type: EntryType,
        childId: Long,
        childName: String,
        childScanlator: String?,
        childUrl: String,
        entryTitle: String,
        sourceId: Long,
    ): EntryDownloadStatus? {
        if (!isApplicable(type)) return null
        return interaction.getStatus(
            entryType = type,
            chapterId = childId,
            chapterName = childName,
            chapterScanlator = childScanlator,
            chapterUrl = childUrl,
            entryTitle = entryTitle,
            sourceId = sourceId,
        )
    }

    override fun statuses(entry: Entry, chapters: List<EntryChapter>): Map<Long, EntryDownloadStatus>? {
        if (!isApplicable(entry.type)) return null
        return interaction.getStatuses(entry, chapters)
    }

    override fun warnings(): Flow<EntryDownloadWarning> = interaction.warnings()

    override suspend fun hasPendingDownloads(): Boolean =
        applicableTypes.isNotEmpty() && interaction.hasPendingDownloads()

    override suspend fun runDownloadsUntilIdle(only: Set<EntryDownloadIdentity>?) {
        if (applicableTypes.isNotEmpty()) interaction.runDownloadsUntilIdle(only)
    }

    override suspend fun queuedNow(): List<EntryDownloadQueueItem> = interaction.queueState.first()
        .flatMap(EntryDownloadQueueGroup::items)
        .filter { isApplicable(it.entryType) }
}
