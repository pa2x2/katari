package app.katari.entry.interactions.chapterwork.work

import app.katari.entry.interactions.chapterwork.EntryChapterWorkHold
import app.katari.entry.interactions.chapterwork.EntryChapterWorkNotificationChapter
import app.katari.entry.interactions.chapterwork.EntryChapterWorkNotificationPresenter
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * One run of the chapter work queue in the background, as each platform's work starts it: it works until no kind has
 * chapters it may work on, showing its progress meanwhile. While every kind with queued chapters is held by its rules
 * it waits; a chapter whose kind the rules start holding keeps its place and starts over once they let it go.
 */
class EntryChapterWorkRun internal constructor(
    private val runner: EntryChapterWorkRunner,
    private val conditions: EntryChapterWorkConditions,
    private val notifications: EntryChapterWorkNotificationPresenter,
) {
    /**
     * @param onPending called each time chapters are pending, before they wait for the rules; Android's worker goes to
     * the foreground there.
     */
    suspend fun run(onPending: suspend () -> Unit = {}) {
        try {
            while ((runner.queuedKinds() - conditions.pausedKinds.first()).isNotEmpty()) {
                onPending()
                runUntilIdle()
            }
        } finally {
            notifications.withdrawProgress()
        }
    }

    /** Waits until a queued kind may run and works on what may, or returns once nothing unpaused is queued. */
    private suspend fun runUntilIdle() = coroutineScope {
        launch {
            combine(runner.active, conditions.holds, runner.queuedKinds) { active, holds, queued ->
                val chapter = active?.let {
                    EntryChapterWorkNotificationChapter(it.kind, it.entry.title, it.chapter.name, it.progress)
                }
                val hold = if (active == null) {
                    queued.firstNotNullOfOrNull { kind -> holds[kind]?.let { EntryChapterWorkHold(kind, it) } }
                } else {
                    null
                }
                chapter to hold
            }.collect { (chapter, hold) -> notifications.showProgress(chapter, hold) }
        }
        val mayRun = combine(runner.queuedKinds, conditions.runnable, conditions.pausedKinds) {
                queued,
                runnable,
                paused,
            ->
            when {
                queued.any { it in runnable } -> true
                // Chapters cancelled or kinds paused while held leave nothing to wait for.
                (queued - paused).isEmpty() -> false
                else -> null
            }
        }.filterNotNull().first()
        if (mayRun) runner.runUntilIdle(conditions.runnable.stateIn(this))
        coroutineContext.cancelChildren()
    }
}
