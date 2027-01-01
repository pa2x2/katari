package app.katari.entry.interactions.chapterwork.work

import app.katari.core.work.BackgroundWork
import app.katari.core.work.BackgroundWorkRequest
import app.katari.core.work.ExistingWorkPolicy
import app.katari.entry.interactions.chapterwork.EntryChapterWorkNotificationPresenter.Companion.WORK_NAME
import dev.zacsweers.metro.Inject

/** Starts the background work that drains the chapter work queue with [EntryChapterWorkRun]. */
@Inject
class EntryChapterWorkController(private val work: BackgroundWork) {
    fun start() {
        // Work arriving after the running pass's last check for more is picked up by the appended one.
        work.enqueue(WORK_NAME, ExistingWorkPolicy.Append, BackgroundWorkRequest(kind = WORK_NAME))
    }
}
