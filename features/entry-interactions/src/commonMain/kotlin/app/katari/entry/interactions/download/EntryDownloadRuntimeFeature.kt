package app.katari.entry.interactions.download

import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.shareIn
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository

internal interface EntryDownloadRuntimeCoordinator : EntryDownloadRuntimeFeature {
    fun events(): Flow<EntryDownloadEvent>

    suspend fun hasPendingDownloads(): Boolean

    suspend fun runDownloadsUntilIdle()
}

internal class DefaultEntryDownloadRuntimeFeature(
    private val applicableTypes: Set<EntryType>,
    private val interaction: EntryDownloadInteraction,
    private val chapterRepository: EntryChapterRepository,
    private val scope: CoroutineScope,
) : EntryDownloadRuntimeCoordinator {
    override val changes: Flow<Unit> = interaction.changes

    override val state: Flow<EntryDownloadRuntimeState> = combine(
        interaction.queueState,
        interaction.isInitializing,
        interaction.isRunning,
        interaction.isPaused,
    ) { queue, isInitializing, isRunning, isPaused ->
        EntryDownloadRuntimeState(
            queue = queue.filter { it.entryType in applicableTypes },
            isInitializing = isInitializing && applicableTypes.isNotEmpty(),
            isRunning = isRunning && applicableTypes.isNotEmpty(),
            isPaused = isPaused && applicableTypes.isNotEmpty(),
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

    override fun clearQueue() {
        if (applicableTypes.isNotEmpty()) interaction.clearQueue()
    }

    override fun reorderQueue(items: List<EntryDownloadQueueItem>) {
        interaction.reorderQueue(items.filter { isApplicable(it.entryType) })
    }

    override fun reorderEntry(type: EntryType, entryId: Long, moveToTop: Boolean) {
        if (isApplicable(type)) interaction.reorderSeries(type, entryId, moveToTop)
    }

    override fun retry(items: List<EntryDownloadQueueItem>) {
        interaction.retryDownloads(items.filter { isApplicable(it.entryType) })
    }

    override fun cancelQueued(items: List<EntryDownloadQueueItem>) {
        interaction.cancelQueuedDownloads(items.filter { isApplicable(it.entryType) })
    }

    override fun cancelQueued(type: EntryType, childId: Long): EntryDownloadStatus? {
        if (!isApplicable(type)) return null
        return interaction.cancelQueuedDownload(type, childId)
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

    override fun events(): Flow<EntryDownloadEvent> = interaction.events()
        .filter { event -> event.entryTypeOrNull()?.let(::isApplicable) != false }

    override suspend fun hasPendingDownloads(): Boolean =
        applicableTypes.isNotEmpty() && interaction.hasPendingDownloads()

    override suspend fun runDownloadsUntilIdle() {
        if (applicableTypes.isNotEmpty()) interaction.runDownloadsUntilIdle()
    }
}

private fun EntryDownloadEvent.entryTypeOrNull(): EntryType? = when (this) {
    is EntryDownloadEvent.Error -> entryType
    is EntryDownloadEvent.Warning -> null
}
