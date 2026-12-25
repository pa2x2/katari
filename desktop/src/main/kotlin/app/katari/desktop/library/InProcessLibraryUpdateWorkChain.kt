package app.katari.desktop.library

import app.katari.desktop.work.ExistingWorkPolicy
import app.katari.desktop.work.InProcessWork
import app.katari.desktop.work.InProcessWorkInfo
import app.katari.desktop.work.InProcessWorkRequest
import app.katari.desktop.work.ResumableWork
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.library.LibraryUpdateInput
import eu.kanade.tachiyomi.data.library.LibraryUpdateSelectionFile
import eu.kanade.tachiyomi.data.library.queue.ChainedLibraryUpdate
import eu.kanade.tachiyomi.data.library.queue.LibraryUpdateWorkChain
import eu.kanade.tachiyomi.data.library.queue.LibraryUpdateWorkChain.Companion.WORK_NAME
import eu.kanade.tachiyomi.data.library.queue.WorkChainLibraryUpdateQueue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import tachiyomi.domain.library.update.model.LibraryUpdateProgress
import tachiyomi.domain.work.WorkOutcome

/**
 * The [LibraryUpdateWorkChain] as one chain of [InProcessWork]: each update is appended to the work named
 * [WORK_NAME], and taking one out cancels only that one.
 */
@Inject
@SingleIn(AppScope::class)
class InProcessLibraryUpdateWorkChain(
    private val work: InProcessWork,
    // The queue reads this chain, and only a running update needs the queue.
    private val queue: Lazy<WorkChainLibraryUpdateQueue>,
    private val selectionFile: LibraryUpdateSelectionFile,
) : LibraryUpdateWorkChain, ResumableWork {
    private val progress = MutableStateFlow<Map<String, LibraryUpdateProgress>>(emptyMap())

    override val kinds: Set<String> = setOf(WORK_NAME)

    override val updates: Flow<List<ChainedLibraryUpdate>> =
        combine(work.works(WORK_NAME), progress) { works, progress -> works.map { it.toChained(progress) } }

    override suspend fun currentUpdates(): List<ChainedLibraryUpdate> {
        val progress = progress.value
        return work.currentWorks(WORK_NAME).map { it.toChained(progress) }
    }

    override suspend fun append(input: LibraryUpdateInput): String {
        return work.enqueue(
            WORK_NAME,
            ExistingWorkPolicy.Append,
            InProcessWorkRequest(resumeAs = WORK_NAME, input = input.encode()) { run ->
                try {
                    queue.value.runUpdate(
                        run.id,
                        input,
                        onProgress = { published -> progress.update { it + (run.id to published) } },
                        onScoped = {},
                    )
                } finally {
                    progress.update { it - run.id }
                }
                WorkOutcome.Done
            },
        )
    }

    override suspend fun remove(update: ChainedLibraryUpdate) {
        val taken = work.currentWorks(WORK_NAME).firstOrNull { it.id == update.id } ?: return
        work.cancelById(taken.id)
        // Its run deletes the selection it was handed, and an update taken out before its turn never runs.
        val profileId = LibraryUpdateInput.profileIdOf(taken.input) ?: return
        LibraryUpdateInput.decode(taken.input, profileId).selectionName?.let(selectionFile::delete)
    }

    override suspend fun resume(kind: String, input: Map<String, String>) {
        LibraryUpdateInput.profileIdOf(input)?.let { val _ = append(LibraryUpdateInput.decode(input, it)) }
    }

    private fun InProcessWorkInfo.toChained(progress: Map<String, LibraryUpdateProgress>) = ChainedLibraryUpdate(
        id = id,
        profileId = LibraryUpdateInput.profileIdOf(input),
        queuedAt = queuedAt,
        isRunning = isRunning,
        progress = progress[id],
    )
}
