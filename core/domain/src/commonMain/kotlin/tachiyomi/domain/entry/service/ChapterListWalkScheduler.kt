package tachiyomi.domain.entry.service

import app.katari.core.work.BackgroundRun
import app.katari.core.work.BackgroundTask
import app.katari.core.work.BackgroundWork
import app.katari.core.work.BackgroundWorkRequest
import app.katari.core.work.ExistingWorkPolicy
import app.katari.core.work.WorkNetwork
import app.katari.core.work.WorkOutcome
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.StringKey
import tachiyomi.domain.entry.interactor.WalkPendingChapterLists

/** Starts reading the older parts of chapter lists in the background, for every entry whose walk goes on. */
@Inject
class ChapterListWalkScheduler(private val work: BackgroundWork) {
    /**
     * [restart] stops a run waiting to retry, as the user's Retry does; otherwise the reading starts after any current
     * run, so a walk started while one runs is never missed.
     */
    fun schedule(restart: Boolean) {
        work.enqueue(
            WORK_NAME,
            if (restart) ExistingWorkPolicy.Replace else ExistingWorkPolicy.Append,
            BackgroundWorkRequest(
                kind = WORK_NAME,
                network = WorkNetwork.Any,
                backoff = WalkPendingChapterLists.BACKOFF,
            ),
        )
    }

    companion object {
        // Work queued under this name stays queued across app updates, so it never changes
        const val WORK_NAME = "ChapterListWalk"
    }
}

@Inject
@ContributesIntoMap(AppScope::class)
@StringKey(ChapterListWalkScheduler.WORK_NAME)
class ChapterListWalkTask(private val walkPendingChapterLists: WalkPendingChapterLists) : BackgroundTask {
    override suspend fun run(run: BackgroundRun): WorkOutcome = walkPendingChapterLists.await(run.attempt)
}
