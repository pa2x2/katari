package app.katari.entry.interactions.chapterwork.work

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailure
import app.katari.entry.interactions.chapterwork.EntryChapterWorkHandler
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.chapterwork.EntryChapterWorkProgress
import app.katari.entry.interactions.chapterwork.EntryChapterWorkResult
import app.katari.entry.interactions.chapterwork.queue.fail
import app.katari.entry.interactions.chapterwork.queue.workKind
import app.katari.translation.api.engine.TranslationEngineProblem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.QueuedChapterWork
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryChapterWorkQueueRepository
import tachiyomi.domain.entry.repository.EntryRepository
import kotlin.time.Duration.Companion.seconds

/** Works on queued chapters of every kind one at a time, in queue order; a finished chapter leaves the queue. */
internal class EntryChapterWorkRunner(
    private val repository: EntryChapterWorkQueueRepository,
    handlers: Set<EntryChapterWorkHandler>,
    private val entries: EntryRepository,
    private val chapters: EntryChapterRepository,
) {
    private val handlers = handlers.associateBy { it.kind }

    private val mutableActive = MutableStateFlow<Active?>(null)

    /** The chapter being worked on, if any. */
    val active: StateFlow<Active?> = mutableActive.asStateFlow()

    @Volatile
    private var work: Deferred<EntryChapterWorkResult>? = null

    /** The kinds with chapters ready to be worked on. */
    val queuedKinds: Flow<Set<EntryChapterWorkKind>> =
        repository.subscribeAll().map(::queuedKinds).distinctUntilChanged()

    suspend fun queuedKinds(): Set<EntryChapterWorkKind> = queuedKinds(repository.getAll())

    /**
     * Works on queued chapters of the kinds in [runnable] until none is left. A chapter whose kind leaves [runnable]
     * stops and stays queued, to go on once its kind may run again.
     */
    suspend fun runUntilIdle(runnable: StateFlow<Set<EntryChapterWorkKind>>) = coroutineScope {
        while (true) {
            val item = next(runnable.value) ?: return@coroutineScope
            val kind = item.workKind
            val handler = handlers.getValue(kind)
            val entry = entries.getEntryById(item.entryId, item.profileId)
            val chapter = chapters.getChapterById(item.chapterId)
            if (entry == null || chapter == null) {
                repository.delete(item.kind, listOf(item.chapterId))
                continue
            }
            val setup = item.setup
            if (setup == null) {
                repository.fail(kind, item.chapterId, EntryChapterWorkFailure.SetupRequired)
                continue
            }
            mutableActive.value = Active(kind, entry, chapter, EntryChapterWorkProgress(0, 0))
            val processing = async { process(handler, entry, chapter, setup) }.also { work = it }
            val held = launch {
                runnable.first { kind !in it }
                processing.cancel()
            }
            val result = try {
                processing.await()
            } catch (_: CancellationException) {
                // Cancelling only this chapter leaves the runner going; it was removed from the queue or is held.
                ensureActive()
                null
            } finally {
                held.cancel()
                work = null
                mutableActive.value = null
            }
            when (result) {
                EntryChapterWorkResult.Done -> repository.delete(item.kind, listOf(item.chapterId))
                is EntryChapterWorkResult.Failed -> if (result.failure.isLackOfNetwork) {
                    // The rules are about to hold the kind until there is a network again, and the chapter with it
                    withTimeoutOrNull(NETWORK_RULE_TIMEOUT) { runnable.first { kind !in it } }
                } else {
                    repository.fail(kind, item.chapterId, result.failure)
                }
                null -> Unit
            }
        }
    }

    /** Stops working on [chapterIds] of [kind] if one of them is being worked on, and returns once that has ended. */
    suspend fun stop(kind: EntryChapterWorkKind, chapterIds: Collection<Long>) {
        val current = mutableActive.value ?: return
        if (current.kind == kind && current.chapter.id in chapterIds) work?.cancelAndJoin()
    }

    private suspend fun process(
        handler: EntryChapterWorkHandler,
        entry: Entry,
        chapter: EntryChapter,
        setup: String,
    ) = try {
        handler.process(entry, chapter, setup) { progress ->
            mutableActive.update { it?.copy(progress = progress) }
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        logcat(LogPriority.ERROR, error) { "Working on chapter ${chapter.id} for ${handler.kind.id} failed" }
        EntryChapterWorkResult.Failed(EntryChapterWorkFailure.Error(error.message))
    }

    private val EntryChapterWorkFailure.isLackOfNetwork: Boolean
        get() = this is EntryChapterWorkFailure.TranslationEngineFailed &&
            failure.problem == TranslationEngineProblem.NoNetwork

    private suspend fun next(runnable: Set<EntryChapterWorkKind>): QueuedChapterWork? =
        repository.getAll().firstOrNull { it.state == QueuedChapterWork.State.Queued && it.workKind in runnable }

    private fun queuedKinds(items: List<QueuedChapterWork>): Set<EntryChapterWorkKind> = items
        .filter { it.state == QueuedChapterWork.State.Queued }
        .mapNotNullTo(HashSet()) { item -> item.workKind.takeIf { it in handlers } }

    data class Active(
        val kind: EntryChapterWorkKind,
        val entry: Entry,
        val chapter: EntryChapter,
        val progress: EntryChapterWorkProgress,
    )

    private companion object {
        /** After it the network is taken to be back already, and the chapter goes on. */
        val NETWORK_RULE_TIMEOUT = 5.seconds
    }
}
