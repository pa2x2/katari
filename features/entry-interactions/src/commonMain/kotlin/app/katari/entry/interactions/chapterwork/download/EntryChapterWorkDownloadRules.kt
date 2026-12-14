package app.katari.entry.interactions.chapterwork.download

import app.katari.entry.interactions.chapterwork.DefaultEntryChapterWorkFeature
import app.katari.entry.interactions.download.EntryAutomaticDownloadFeature
import app.katari.entry.interactions.download.EntryDownloadInteraction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryChapterWorkQueueRepository
import tachiyomi.domain.entry.repository.EntryRepository

/**
 * Queues downloads for each kind as its rules ask: every chapter newly queued for download of a series that has the
 * kind work on its downloads, and every chapter automatic download fetches while the kind works on new chapters. The
 * series setting applies to downloads the category rules skip; chapters already queued for a kind keep their item.
 *
 * Only chapters added to the download queue count, so pausing or restarting downloads does not bring back work the
 * user cancelled. Both rules are handled one event at a time so neither queues a chapter twice.
 */
internal class EntryChapterWorkDownloadRules(
    private val download: EntryDownloadInteraction,
    private val automaticDownload: EntryAutomaticDownloadFeature,
    private val features: Collection<DefaultEntryChapterWorkFeature>,
    private val repository: EntryChapterWorkQueueRepository,
    private val entries: EntryRepository,
    private val chapters: EntryChapterRepository,
) {
    suspend fun run() {
        // The restored download queue is the baseline; its chapters were queued before this process started.
        download.isInitializing.first { !it }
        merge(newlyQueued(), automaticDownload.scheduled.map { Queued.Automatically(it.entry, it.chapters) })
            .collect { queued ->
                when (queued) {
                    is Queued.ForDownload -> onQueuedForDownload(queued.entryId, queued.chapterIds)
                    is Queued.Automatically ->
                        features
                            .filter { it.handler.preferences.newChapters.get() }
                            .forEach { enqueue(it, queued.entry, queued.chapters) }
                }
            }
    }

    private fun newlyQueued(): Flow<Queued.ForDownload> = flow {
        var known: Set<Long>? = null
        download.queueState
            .map { groups -> groups.flatMap { it.items } }
            .collect { items ->
                val previous = known
                known = items.mapTo(HashSet()) { it.childId }
                if (previous == null) return@collect
                items.filter { it.childId !in previous }
                    .groupBy({ it.entryId }, { it.childId })
                    .forEach { (entryId, chapterIds) -> emit(Queued.ForDownload(entryId, chapterIds)) }
            }
    }

    private suspend fun onQueuedForDownload(entryId: Long, chapterIds: List<Long>) {
        val entry = entries.getEntryById(entryId) ?: return
        val worksOnDownloads = features.filter { it.handler.worksOnDownloads(entry).first() }
        if (worksOnDownloads.isEmpty()) return
        val queued = chapterIds.mapNotNull { chapters.getChapterById(it) }
        worksOnDownloads.forEach { enqueue(it, entry, queued) }
    }

    private suspend fun enqueue(feature: DefaultEntryChapterWorkFeature, entry: Entry, chapters: List<EntryChapter>) {
        val queued = repository.getAll().filter { it.kind == feature.kind.id }.mapTo(HashSet()) { it.chapterId }
        feature.enqueueWithCurrentSettings(entry, chapters.filter { it.id !in queued })
    }

    private sealed interface Queued {
        data class ForDownload(val entryId: Long, val chapterIds: List<Long>) : Queued

        data class Automatically(val entry: Entry, val chapters: List<EntryChapter>) : Queued
    }
}
