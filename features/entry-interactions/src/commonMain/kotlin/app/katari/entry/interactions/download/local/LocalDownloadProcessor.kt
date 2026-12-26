package app.katari.entry.interactions.download.local

import app.katari.entry.interactions.download.EntryChapterMove
import app.katari.entry.interactions.download.EntryDownloadQueueGroup
import app.katari.entry.interactions.download.EntryDownloadQueueItem
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.interactions.download.EntryDownloadStatus
import app.katari.entry.interactions.download.EntrySourceDownloadProcessor
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.local.download.LocalChapterDownloads
import tachiyomi.source.local.server.FilePlace
import tachiyomi.source.local.server.LocalTitleKey
import tachiyomi.source.local.server.LocalTitlePlaces

/**
 * Downloads chapters of local titles from the sync server into the titles' own folders. What the person put there
 * themselves shows as [EntryDownloadState.KEPT] and never counts as a download.
 */
@Inject
@SingleIn(AppScope::class)
internal class LocalDownloadProcessor(
    private val queue: LocalDownloadQueue,
    private val chapterDownloads: LocalChapterDownloads,
    private val places: LocalTitlePlaces,
    private val chapterRepository: EntryChapterRepository,
    private val sourceManager: SourceManager,
) : EntrySourceDownloadProcessor {
    // Right away: the titles' folders can take seconds to look through, and screens of every source wait for this
    override val changes: Flow<Unit> = places.changes.map {}.onStart { emit(Unit) }
    override val isInitializing: Flow<Boolean> = queue.isRestored.map { !it }
    override val isRunning: Flow<Boolean> = queue.isRunning
    override val queueState: Flow<List<EntryDownloadQueueGroup>> = queue.downloads.map { downloads ->
        downloads.groupBy { it.entry.type }.map { (type, ofType) ->
            EntryDownloadQueueGroup(
                sourceId = LOCAL_SOURCE_ID,
                sourceName = sourceManager.getOrStub(LOCAL_SOURCE_ID).name,
                entryType = type,
                items = ofType.map(LocalDownload::toQueueItem),
            )
        }
    }

    override fun updates(): Flow<EntryDownloadStatus> = queue.updates

    override suspend fun hasPendingDownloads(): Boolean = queue.hasPending()

    override suspend fun runDownloadsUntilIdle(only: Set<Long>?) = queue.run(only)

    override fun startDownloads() = queue.start()

    override fun retryDownloads(chapterIds: Collection<Long>) = queue.start(chapterIds)

    override fun pauseDownloads() = queue.pause()

    override fun clearQueue() = queue.clear()

    override fun invalidateCache() = places.lookAgain(null)

    override fun renameSource(oldSource: UnifiedSource, newSource: UnifiedSource) = Unit

    override fun reorderQueue(items: List<EntryDownloadQueueItem>) = queue.reorder { downloads ->
        val byId = downloads.associateBy(LocalDownload::id)
        items.mapNotNull { byId[it.childId] }
    }

    override fun reorderSeries(entryId: Long, moveToTop: Boolean) = queue.reorder { downloads ->
        val (series, others) = downloads.partition { it.entry.id == entryId }
        if (moveToTop) series + others else others + series
    }

    override fun cancelQueuedDownloads(items: List<EntryDownloadQueueItem>) = queue.remove(items.map { it.childId })

    override suspend fun queue(entry: Entry, chapters: List<EntryChapter>, autoStart: Boolean) {
        places.changes.first()
        queue.add(entry, chapters.filter { placeOf(entry, it) is FilePlace.OnServer })
        if (autoStart) queue.start()
    }

    override suspend fun download(entry: Entry, chapters: List<EntryChapter>, startNow: Boolean) {
        val ids = chapters.map(EntryChapter::id)
        queue(entry, chapters, autoStart = false)
        if (startNow) queue.promote(ids)
        queue.start(ids)
    }

    override suspend fun resolveBulkDownloadCandidatePool(
        entry: Entry,
        candidates: List<EntryChapter>?,
    ): List<EntryChapter> {
        places.changes.first()
        return (candidates ?: chapterRepository.getChaptersByEntryIdAwait(entry.id))
            .filter { placeOf(entry, it) is FilePlace.OnServer }
    }

    override suspend fun delete(entry: Entry, chapters: List<EntryChapter>) {
        queue.remove(chapters.map(EntryChapter::id))
        chapterDownloads.delete(entry.titleKey, chapters.map(EntryChapter::url))
    }

    override suspend fun deleteEntryDownloads(entry: Entry): Boolean {
        queue.remove(queue.downloads.value.filter { it.entry.id == entry.id }.map(LocalDownload::id))
        chapterDownloads.deleteAll(entry.titleKey)
        return !hasDownloads(entry)
    }

    override fun hasDownloads(entry: Entry): Boolean = places.titles[entry.titleKey]?.downloads().orEmpty().isNotEmpty()

    override fun getDownloadedChapterIds(entry: Entry, chapters: List<EntryChapter>): Set<Long> = chapters
        .filter { placeOf(entry, it) == FilePlace.Downloaded }
        .mapTo(HashSet(), EntryChapter::id)

    override suspend fun moveDownloads(from: Entry, to: Entry, moves: List<EntryChapterMove>) = Unit

    override fun getTotalDownloadCount(): Int = places.titles.values.sumOf { it.downloads().size }

    override fun isDownloaded(entry: Entry, chapter: EntryChapter, skipCache: Boolean): Boolean {
        if (skipCache) places.lookAgain(entry.titleKey)
        return placeOf(entry, chapter) !is FilePlace.OnServer
    }

    override fun getStatus(
        entryType: EntryType,
        chapterId: Long,
        chapterName: String,
        chapterScanlator: String?,
        chapterUrl: String,
        entryTitle: String,
        sourceId: Long,
    ): EntryDownloadStatus = queue.downloads.value.firstOrNull { it.id == chapterId }?.toStatus()
        ?: EntryDownloadStatus(entryType, chapterId, stateOf(places.chapter(entryType, chapterUrl)))

    override fun getStatuses(entry: Entry, chapters: List<EntryChapter>): Map<Long, EntryDownloadStatus> {
        val queued = queue.downloads.value.associateBy(LocalDownload::id)
        return chapters.associate { chapter ->
            val status = queued[chapter.id]?.toStatus()
                ?: EntryDownloadStatus(entry.type, chapter.id, stateOf(placeOf(entry, chapter)))
            chapter.id to status
        }
    }

    override fun cancelQueuedDownload(chapterId: Long): EntryDownloadStatus? {
        val download = queue.downloads.value.firstOrNull { it.id == chapterId } ?: return null
        queue.remove(listOf(chapterId))
        return download.toStatus().copy(state = EntryDownloadState.NOT_DOWNLOADED, progress = 0, failure = null)
    }

    private fun placeOf(entry: Entry, chapter: EntryChapter): FilePlace? = places.chapter(entry.type, chapter.url)

    private fun stateOf(place: FilePlace?): EntryDownloadState = when (place) {
        is FilePlace.OnServer -> EntryDownloadState.NOT_DOWNLOADED
        FilePlace.Downloaded -> EntryDownloadState.DOWNLOADED
        is FilePlace.Own, null -> EntryDownloadState.KEPT
    }

    private val Entry.titleKey get() = LocalTitleKey(type, url)
}
