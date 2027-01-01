package eu.kanade.tachiyomi.data.library.queue

import app.katari.core.work.BackgroundRun
import app.katari.core.work.BackgroundTask
import app.katari.core.work.BackgroundWork
import app.katari.core.work.BackgroundWorkRequest
import app.katari.core.work.ExistingWorkPolicy
import app.katari.core.work.QueuedWork
import app.katari.core.work.WorkOutcome
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.StringKey
import eu.kanade.tachiyomi.data.library.LibraryUpdateInput
import eu.kanade.tachiyomi.data.library.LibraryUpdateSelectionFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import tachiyomi.domain.library.update.model.LibraryUpdateProgress

/**
 * The background work under the library update queue: one chain of updates that run one after another in the order
 * they were added. [WorkChainLibraryUpdateQueue] holds the queue's rules on top of it.
 */
@Inject
@SingleIn(AppScope::class)
class LibraryUpdateWorkChain(
    private val work: BackgroundWork,
    private val selectionFile: LibraryUpdateSelectionFile,
) {
    private val progress = MutableStateFlow<Map<String, LibraryUpdateProgress>>(emptyMap())

    /** The updates in the chain that haven't ended, running or waiting. */
    val updates: Flow<List<ChainedLibraryUpdate>> =
        combine(work.works(WORK_NAME), progress) { works, progress -> works.map { it.toChained(progress) } }

    suspend fun currentUpdates(): List<ChainedLibraryUpdate> {
        return work.currentWorks(WORK_NAME).map { it.toChained(progress.value) }
    }

    /**
     * Adds an update of [input] behind every update in the chain.
     *
     * @return its [ChainedLibraryUpdate.id].
     */
    fun append(input: LibraryUpdateInput): String {
        return work.enqueue(
            WORK_NAME,
            ExistingWorkPolicy.Append,
            BackgroundWorkRequest(kind = WORK_NAME, input = input.encode()),
        )
    }

    /** Takes [update] out of the chain: a running one ends, a waiting one never runs, and those behind it go on. */
    suspend fun remove(update: ChainedLibraryUpdate) {
        val taken = work.currentWorks(WORK_NAME).firstOrNull { it.id == update.id } ?: return
        work.remove(taken.id)
        // Its run deletes the selection it was handed, and an update taken out before its turn never runs.
        LibraryUpdateInput.decode(taken.input)?.selectionName?.let(selectionFile::delete)
    }

    /** Runs the chain's update [id], whose progress [update] tells through what it gets. */
    internal suspend fun runChained(id: String, update: suspend (suspend (LibraryUpdateProgress) -> Unit) -> Unit) {
        try {
            update { published -> progress.update { it + (id to published) } }
        } finally {
            progress.update { it - id }
        }
    }

    private fun QueuedWork.toChained(progress: Map<String, LibraryUpdateProgress>) = ChainedLibraryUpdate(
        id = id,
        profileId = LibraryUpdateInput.profileIdOf(input),
        queuedAt = queuedAt,
        isRunning = isRunning,
        progress = progress[id],
    )

    companion object {
        // Work queued under this name stays queued across app updates, so it never changes
        const val WORK_NAME = "LibraryUpdate-queue"
    }
}

/**
 * One update in the [LibraryUpdateWorkChain].
 *
 * @property profileId null for an update queued by a version that didn't record its profile.
 * @property queuedAt when it was added, in milliseconds since the epoch; [Long.MAX_VALUE] when unknown.
 * @property progress how far a running update got, once it has published any.
 */
data class ChainedLibraryUpdate(
    val id: String,
    val profileId: Long?,
    val queuedAt: Long,
    val isRunning: Boolean,
    val progress: LibraryUpdateProgress?,
)

/** Runs one update of the [LibraryUpdateWorkChain]. */
@Inject
@ContributesIntoMap(AppScope::class)
@StringKey(LibraryUpdateWorkChain.WORK_NAME)
class LibraryUpdateTask(
    private val chain: LibraryUpdateWorkChain,
    private val queue: WorkChainLibraryUpdateQueue,
) : BackgroundTask {
    override suspend fun run(run: BackgroundRun): WorkOutcome {
        val input = LibraryUpdateInput.decode(run.input) ?: return WorkOutcome.Failed
        chain.runChained(run.id) { onProgress ->
            queue.runUpdate(run.id, input, onProgress = onProgress, onScoped = run::goForeground)
        }
        return WorkOutcome.Done
    }
}
