package app.katari.entry.interactions.chapterwork.notification

import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.chapterwork.EntryChapterWorkNotificationPresenter
import app.katari.entry.interactions.chapterwork.work.EntryChapterWorkConditions
import app.katari.entry.interactions.chapterwork.work.EntryChapterWorkRunner
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Shows each kind that was paused with chapters left, so it can be resumed or cleared from the notifications after the
 * run's progress notification is gone, and takes the notice away once that no longer holds.
 */
internal class EntryChapterWorkPausedNotification(
    private val kinds: Set<EntryChapterWorkKind>,
    private val conditions: EntryChapterWorkConditions,
    private val runner: EntryChapterWorkRunner,
    private val notifications: EntryChapterWorkNotificationPresenter,
) {
    suspend fun run() = coroutineScope {
        kinds.forEach { kind -> launch { follow(kind) } }
    }

    private suspend fun follow(kind: EntryChapterWorkKind) {
        // A kind already paused when the app starts is not announced again.
        var wasPaused: Boolean? = null
        val pending = runner.queuedKinds.map { kind in it }.distinctUntilChanged()
        combine(conditions.paused(kind), pending, ::Pair).collect { (paused, hasPending) ->
            if (!paused || !hasPending) {
                notifications.withdrawPaused(kind)
            } else if (wasPaused == false) {
                notifications.showPaused(kind)
            }
            wasPaused = paused
        }
    }
}
