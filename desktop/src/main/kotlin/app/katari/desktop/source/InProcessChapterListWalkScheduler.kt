package app.katari.desktop.source

import app.katari.desktop.work.ExistingWorkPolicy
import app.katari.desktop.work.InProcessWork
import app.katari.desktop.work.InProcessWorkRequest
import app.katari.desktop.work.ResumableWork
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.domain.entry.interactor.WalkPendingChapterLists
import tachiyomi.domain.entry.service.ChapterListWalkScheduler
import tachiyomi.domain.entry.service.ChapterListWalkScheduler.Companion.WORK_NAME

/** Reads the older parts of chapter lists as [InProcessWork], online and one walk run after another. */
@Inject
@SingleIn(AppScope::class)
class InProcessChapterListWalkScheduler(
    private val work: InProcessWork,
    // Reading a part of a chapter list can start another walk, which schedules this.
    private val walkPendingChapterLists: () -> WalkPendingChapterLists,
) : ChapterListWalkScheduler, ResumableWork {
    override val kinds: Set<String> = setOf(WORK_NAME)

    override fun schedule(restart: Boolean) {
        work.enqueue(
            WORK_NAME,
            if (restart) ExistingWorkPolicy.Replace else ExistingWorkPolicy.Append,
            InProcessWorkRequest(
                resumeAs = WORK_NAME,
                requiresNetwork = true,
                backoff = WalkPendingChapterLists.BACKOFF,
            ) { run -> walkPendingChapterLists().await(run.attempt) },
        )
    }

    override suspend fun resume(kind: String, input: Map<String, String>) {
        schedule(restart = false)
    }
}
