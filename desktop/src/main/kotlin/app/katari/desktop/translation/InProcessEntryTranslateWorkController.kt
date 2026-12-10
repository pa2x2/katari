package app.katari.desktop.translation

import app.katari.desktop.work.ExistingWorkPolicy
import app.katari.desktop.work.InProcessWork
import app.katari.desktop.work.InProcessWorkRequest
import app.katari.desktop.work.ResumableWork
import app.katari.entry.interactions.translate.work.EntryTranslateRun
import app.katari.entry.interactions.translate.work.EntryTranslateWorkController
import app.katari.entry.interactions.translate.work.EntryTranslateWorkController.Companion.WORK_NAME
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.domain.work.WorkOutcome

/** Drains the translation queue as [InProcessWork], one run after another, as Android's translation worker does. */
@Inject
@SingleIn(AppScope::class)
class InProcessEntryTranslateWorkController(
    private val work: InProcessWork,
    private val run: () -> EntryTranslateRun,
) : EntryTranslateWorkController, ResumableWork {
    override val kinds: Set<String> = setOf(WORK_NAME)

    override fun start() {
        // Work arriving after the running pass's last check for more is picked up by the appended one.
        work.enqueue(
            WORK_NAME,
            ExistingWorkPolicy.Append,
            InProcessWorkRequest(resumeAs = WORK_NAME) {
                run().run()
                WorkOutcome.Done
            },
        )
    }

    override suspend fun resume(kind: String, input: Map<String, String>) {
        start()
    }
}
