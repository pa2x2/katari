package app.katari.core.work

import kotlinx.serialization.Serializable
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * How long background work waits before it runs again after a [WorkOutcome.RetryLater]: the [initialDelay] after the
 * first run, then doubled after each later run, or grown by it when [exponential] is false.
 */
@Serializable
data class WorkBackoff(val initialDelay: Duration, val exponential: Boolean = true) {
    companion object {
        val DEFAULT = WorkBackoff(initialDelay = 30.seconds)
    }
}
