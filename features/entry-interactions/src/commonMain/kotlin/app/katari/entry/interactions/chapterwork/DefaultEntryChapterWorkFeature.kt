package app.katari.entry.interactions.chapterwork

import app.katari.entry.interactions.chapterwork.queue.EntryChapterWorkFailureCodec
import app.katari.entry.interactions.chapterwork.queue.isLackOfDownload
import app.katari.entry.interactions.chapterwork.work.EntryChapterWorkConditions
import app.katari.entry.interactions.chapterwork.work.EntryChapterWorkController
import app.katari.entry.interactions.chapterwork.work.EntryChapterWorkRunner
import app.katari.entry.interactions.download.EntryDownloadInteraction
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.QueuedChapterWork
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryChapterWorkQueueRepository
import tachiyomi.domain.entry.repository.EntryNewChapterModesRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.library.model.EntryRuleMode
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID

@OptIn(ExperimentalCoroutinesApi::class)
internal class DefaultEntryChapterWorkFeature(
    val handler: EntryChapterWorkHandler,
    private val applicableTypes: Set<EntryType>,
    private val repository: EntryChapterWorkQueueRepository,
    private val download: EntryDownloadInteraction,
    private val entries: EntryRepository,
    private val chapters: EntryChapterRepository,
    private val runner: EntryChapterWorkRunner,
    private val work: EntryChapterWorkController,
    conditions: EntryChapterWorkConditions,
    private val modes: EntryNewChapterModesRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : EntryChapterWorkFeature {
    override val kind: EntryChapterWorkKind = handler.kind

    override val isOffered: Boolean get() = applicableTypes.isNotEmpty()

    // Results are kept with the downloads, and those of local titles lie among the person's own files
    override fun isApplicable(type: EntryType, sourceId: Long): Boolean =
        type in applicableTypes && sourceId != LOCAL_SOURCE_ID

    fun isApplicable(entry: Entry): Boolean = isApplicable(entry.type, entry.source)

    /** What [entry] chose for this kind's work on its new chapters. */
    suspend fun mode(entry: Entry): EntryRuleMode = modes.getByEntryId(entry.id)[kind.id] ?: EntryRuleMode.FOLLOW_RULES

    /** Whether this kind works on the new chapters automatic download fetches for [entry]. */
    suspend fun worksOnNewChapters(entry: Entry): Boolean = isApplicable(entry) && worksOn(mode(entry))

    /** Whether this kind works on new chapters of an entry that chose [mode]. */
    fun worksOn(mode: EntryRuleMode): Boolean = when (mode) {
        EntryRuleMode.ALWAYS -> true
        EntryRuleMode.NEVER -> false
        EntryRuleMode.FOLLOW_RULES -> handler.preferences.newChapters.get()
    }

    override val waiting: Flow<EntryChapterWorkWaiting?> = conditions.waiting(kind)

    override val paused: Flow<Boolean> = conditions.paused(kind)

    override fun pause() {
        // The runner sees the preference change and stops this kind's chapter; other kinds go on.
        handler.preferences.queuePaused.set(true)
    }

    override fun resume() {
        handler.preferences.queuePaused.set(false)
        work.start()
    }

    private val items: Flow<List<QueuedChapterWork>> =
        repository.subscribeAll().map { items -> items.filter { it.kind == kind.id } }

    override val queue: Flow<List<EntryChapterWorkQueueItem>> =
        combine(items, runner.active) { items, active ->
            items.map { item -> EntryChapterWorkQueueItem(item.entryId, item.chapterId, item.status(active)) }
        }

    override fun observeStatuses(entry: Entry): Flow<Map<Long, EntryChapterWorkStatus>> {
        if (!isApplicable(entry)) return flowOf(emptyMap())
        // Only downloaded chapters can have a result, and it goes when they do.
        val done = combine(
            chapters.getChaptersByEntryId(entry.id),
            handler.changes.onStart { emit(Unit) },
            download.changes.onStart { emit(Unit) },
        ) { entryChapters, _, _ -> entryChapters }
            .mapLatest { entryChapters ->
                handler.doneChapters(entry, entryChapters.filter { download.isDownloaded(entry, it) })
            }
        val queued = combine(items, runner.active) { items, active ->
            items.filter { it.entryId == entry.id }.associate { it.chapterId to it.status(active) }
        }
        return combine(done, queued) { finished, pending ->
            finished.associateWith { EntryChapterWorkStatus.Done } + pending
        }.distinctUntilChanged()
    }

    /**
     * Queues [chapters] to be worked on with [setup]. Chapters not downloaded yet wait for their download, which the
     * caller queues; when [startNow] is set they go ahead of the rest of the queue.
     */
    suspend fun enqueue(entry: Entry, chapters: List<EntryChapter>, setup: String, startNow: Boolean) {
        if (!isApplicable(entry) || chapters.isEmpty()) return
        val (downloaded, waiting) = chapters.partition { download.isDownloaded(entry, it) }
        mapOf(
            QueuedChapterWork.State.WaitingForDownload to waiting,
            QueuedChapterWork.State.Queued to downloaded,
        )
            .filterValues { it.isNotEmpty() }
            .forEach { (state, group) ->
                repository.enqueue(
                    kind.id,
                    entry.id,
                    group.map { it.id },
                    state,
                    setup,
                    first = startNow,
                    queuedAt = clock(),
                )
            }
    }

    override suspend fun enqueueWithCurrentSettings(entry: Entry, chapters: List<EntryChapter>) {
        if (!isApplicable(entry)) return
        chapters.groupBy(EntryChapter::language).forEach { (language, group) ->
            when (val setup = handler.currentSetup(entry, language)) {
                is EntryChapterWorkSetup.Ready -> enqueue(entry, group, setup.setup, startNow = false)
                is EntryChapterWorkSetup.NeedsUser -> repository.enqueue(
                    kind.id,
                    entry.id,
                    group.map { it.id },
                    QueuedChapterWork.State.Failed,
                    setup = null,
                    first = false,
                    queuedAt = clock(),
                    failure = EntryChapterWorkFailureCodec.encode(setup.failure),
                )
                EntryChapterWorkSetup.Off -> Unit
            }
        }
    }

    override suspend fun startNow(chapterIds: List<Long>) {
        repository.moveToFront(kind.id, chapterIds)
        work.start()
    }

    override suspend fun retry(chapterIds: List<Long>) {
        val failed = repository.getByChapters(chapterIds).filter {
            it.kind == kind.id && it.state == QueuedChapterWork.State.Failed
        }
        val setups = mutableMapOf<Pair<Long, String?>, EntryChapterWorkSetup>()
        failed.forEach { item ->
            val entry = entries.getEntryById(item.entryId, item.profileId)
            val chapter = chapters.getChapterById(item.chapterId)
            if (entry == null || chapter == null) {
                repository.delete(kind.id, listOf(item.chapterId))
                return@forEach
            }
            // The frozen setup stopped working, so the chapter is worked on with what the settings resolve to now.
            val setup = if (item.setupStoppedWorking()) {
                val current = setups.getOrPut(entry.id to chapter.language) {
                    handler.currentSetup(entry, chapter.language)
                }
                (current as? EntryChapterWorkSetup.Ready)?.setup ?: item.setup ?: return@forEach
            } else {
                null
            }
            val downloaded = download.isDownloaded(entry, chapter)
            val state = if (downloaded) {
                QueuedChapterWork.State.Queued
            } else {
                QueuedChapterWork.State.WaitingForDownload
            }
            if (setup != null) {
                repository.enqueue(
                    kind.id,
                    entry.id,
                    listOf(chapter.id),
                    state,
                    setup,
                    first = false,
                    queuedAt = clock(),
                )
            } else {
                repository.setState(kind.id, item.chapterId, state)
            }
            // A chapter whose download failed or went away is downloaded again before it is worked on.
            if (!downloaded) download.download(entry, listOf(chapter))
        }
    }

    override suspend fun retryFailed() {
        retry(
            repository.subscribeFailed().first()
                .filter { it.kind == kind.id && !EntryChapterWorkFailureCodec.decode(it.failure).isLackOfDownload }
                .map { it.chapterId },
        )
    }

    override suspend fun undoneDownloads(entry: Entry): List<EntryChapter> {
        if (!isApplicable(entry)) return emptyList()
        val downloaded = chapters.getChaptersByEntryIdAwait(entry.id).filter { download.isDownloaded(entry, it) }
        val done = handler.doneChapters(entry, downloaded)
        val queued = repository.getAll().filter { it.kind == kind.id }.mapTo(HashSet()) { it.chapterId }
        return downloaded.filter { it.id !in done && it.id !in queued }
    }

    override suspend fun cancel(chapterIds: List<Long>) {
        val cancelled = repository.getAll().filter { it.kind == kind.id && it.chapterId in chapterIds }
        repository.delete(kind.id, chapterIds)
        runner.stop(kind, chapterIds)
        cancelled.groupBy(QueuedChapterWork::entryId, QueuedChapterWork::chapterId).forEach { (entryId, ids) ->
            val entry = entries.getEntryById(entryId) ?: return@forEach
            handler.discardUnfinished(entry, ids.mapNotNull { chapters.getChapterById(it) })
        }
    }

    override suspend fun cancelAll() {
        cancel(repository.getAll().filter { it.kind == kind.id }.map { it.chapterId })
    }

    override suspend fun deleteResults(entry: Entry, chapters: List<EntryChapter>) {
        if (!isApplicable(entry)) return
        handler.deleteResults(entry, chapters)
    }

    private fun QueuedChapterWork.setupStoppedWorking(): Boolean = setup == null ||
        when (EntryChapterWorkFailureCodec.decode(failure)) {
            EntryChapterWorkFailure.SetupRequired, is EntryChapterWorkFailure.TranslationEngineFailed -> true
            else -> false
        }

    private fun QueuedChapterWork.status(active: EntryChapterWorkRunner.Active?) = when (state) {
        QueuedChapterWork.State.WaitingForDownload -> EntryChapterWorkStatus.WaitingForDownload
        QueuedChapterWork.State.Failed -> EntryChapterWorkStatus.Failed(
            EntryChapterWorkFailureCodec.decode(failure),
        )
        QueuedChapterWork.State.Queued ->
            active
                ?.takeIf { it.kind == this@DefaultEntryChapterWorkFeature.kind && it.chapter.id == chapterId }
                ?.let { EntryChapterWorkStatus.Working(it.progress) }
                ?: EntryChapterWorkStatus.Queued
    }
}
