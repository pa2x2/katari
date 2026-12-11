package app.katari.sourcemigration.work

import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * Which sessions' review screens show, counted, as more than one screen can show the same session. While one shows,
 * the session's progress shows there rather than in notifications, and the review takes down what was posted before.
 */
@Inject
@SingleIn(AppScope::class)
class SourceMigrationReviewVisibility(
    // Lazy, as the notifier asks this before each notification
    private val notifier: Lazy<SourceMigrationNotifier>,
) {
    private val shownCounts = mutableMapOf<SourceMigrationSessionId, Int>()

    fun shown(sessionId: SourceMigrationSessionId) {
        synchronized(shownCounts) { shownCounts[sessionId] = shownCounts.getOrDefault(sessionId, 0) + 1 }
        notifier.value.withdraw(sessionId)
    }

    fun hidden(sessionId: SourceMigrationSessionId) {
        synchronized(shownCounts) {
            val remaining = shownCounts.getOrDefault(sessionId, 0) - 1
            if (remaining > 0) shownCounts[sessionId] = remaining else shownCounts.remove(sessionId)
        }
    }

    fun isShown(sessionId: SourceMigrationSessionId): Boolean = synchronized(shownCounts) { sessionId in shownCounts }
}
