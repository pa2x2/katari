package tachiyomi.domain.entry.model

import kotlin.time.Duration.Companion.hours

/**
 * The time [unlockAt], in epoch milliseconds, that a library series' source gave for one of its chapters to open, while
 * no refresh has found that chapter open.
 *
 * @property triedAt when a refresh of the series last succeeded or failed, in epoch milliseconds; 0 if none did.
 */
data class ScheduledUnlock(
    val profileId: Long,
    val entryId: Long,
    val unlockAt: Long,
    val triedAt: Long,
) {
    /**
     * When to check the series for the chapter: as it opens, and after a check that failed or came before the source
     * opened it, once it is twice as late as it was then. One opened some hours late is found soon after, and one its
     * source never opens is checked ever less often.
     */
    val checkAt: Long
        get() {
            val lateBy = triedAt - unlockAt
            return if (lateBy < 0) unlockAt else triedAt + maxOf(lateBy, SHORTEST_WAIT)
        }

    private companion object {
        val SHORTEST_WAIT = 1.hours.inWholeMilliseconds
    }
}
