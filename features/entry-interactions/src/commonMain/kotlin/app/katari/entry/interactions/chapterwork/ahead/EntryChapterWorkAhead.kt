package app.katari.entry.interactions.chapterwork.ahead

import app.katari.entry.interactions.chapterwork.DefaultEntryChapterWorkFeature
import app.katari.entry.interactions.download.EntryDownloadInteraction
import app.katari.entry.interactions.download.EntryDownloadState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tachiyomi.domain.entry.interactor.GetEntryWithChapters
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryRepository

/**
 * Works on the next unread chapters ahead of the reader once a quarter of the current one is read, as download ahead
 * downloads them, for each kind as far ahead as it is set to, in series the kind works on new chapters of. Only
 * chapters that are downloaded or queued for download can be worked on; chapters a kind already did or queued are left
 * alone.
 */
internal class EntryChapterWorkAhead(
    private val features: Collection<DefaultEntryChapterWorkFeature>,
    private val download: EntryDownloadInteraction,
    private val getEntryWithChapters: GetEntryWithChapters,
    private val entries: EntryRepository,
) {
    private val mutex = Mutex()

    /** Chapters whose progress already triggered work ahead in this process. */
    private val triggered = mutableSetOf<Long>()

    suspend fun onProgressed(
        visibleEntry: Entry,
        child: EntryChapter,
        fraction: Double,
        deduplicateByNumber: Boolean,
    ) {
        if (!fraction.isFinite() || fraction < THRESHOLD) return
        val amounts = features.associateWith { it.handler.preferences.aheadWhileReading.get() }.filterValues { it > 0 }
        if (amounts.isEmpty()) return
        mutex.withLock {
            if (child.id in triggered) return
            val order = getEntryWithChapters.awaitReadingOnFrom(visibleEntry, child, deduplicateByNumber)
            val index = order.indexOfFirst { it.id == child.id }
            if (index < 0) return
            triggered += child.id
            val queuedForDownload = download.queueState.first()
                .flatMap { it.items }
                .filter { it.state != EntryDownloadState.ERROR }
                .mapTo(HashSet()) { it.childId }
            val unread = order.drop(index + 1).filterNot(EntryChapter::read)
            amounts.forEach { (feature, amount) ->
                unread.take(amount)
                    .groupBy(EntryChapter::entryId)
                    .forEach { (entryId, upcoming) ->
                        val entry = entries.getEntryById(entryId) ?: return@forEach
                        if (!feature.worksOnNewChapters(entry)) return@forEach
                        val statuses = feature.observeStatuses(entry).first()
                        val chapters = upcoming.filter { chapter ->
                            chapter.id !in statuses &&
                                (chapter.id in queuedForDownload || download.isDownloaded(entry, chapter))
                        }
                        feature.enqueueWithCurrentSettings(entry, chapters)
                    }
            }
        }
    }

    private companion object {
        /** The share of a chapter read before the next ones are worked on, as for download ahead. */
        const val THRESHOLD = 0.25
    }
}
