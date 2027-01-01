package app.katari.sourcemigration.work

import app.katari.core.work.BackgroundWork
import app.katari.core.work.BackgroundWorkRequest
import app.katari.core.work.ExistingWorkPolicy
import app.katari.core.work.WorkBackoff
import app.katari.core.work.WorkNetwork
import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import dev.zacsweers.metro.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * The background work of Source Migration sessions, which [SourceMigrationStages] starts and stops as a session moves
 * through its stages. Each session runs at most one discovery and one execution; starting one replaces the session's
 * earlier one of the same kind.
 */
@Inject
class SourceMigrationWork(private val work: BackgroundWork) {
    /** Finds candidates for the session's queued entries, once the device is online. */
    fun startDiscovery(sessionId: SourceMigrationSessionId) {
        val request = BackgroundWorkRequest(
            kind = DISCOVERY_WORK_NAME,
            input = inputOf(sessionId),
            network = WorkNetwork.Any,
            backoff = BACKOFF,
        )
        work.enqueue(discoveryWorkName(sessionId), ExistingWorkPolicy.Replace, request)
    }

    fun stopDiscovery(sessionId: SourceMigrationSessionId) = work.cancel(discoveryWorkName(sessionId))

    /** Migrates the session's planned entries. */
    fun startExecution(sessionId: SourceMigrationSessionId) {
        val request = BackgroundWorkRequest(
            kind = EXECUTION_WORK_NAME,
            input = inputOf(sessionId),
            backoff = BACKOFF,
        )
        work.enqueue(executionWorkName(sessionId), ExistingWorkPolicy.Replace, request)
    }

    fun stopExecution(sessionId: SourceMigrationSessionId) = work.cancel(executionWorkName(sessionId))

    /** Stops all of the session's work and waits until none of it is left. */
    suspend fun stopSession(sessionId: SourceMigrationSessionId) {
        work.cancelAndJoin(discoveryWorkName(sessionId))
        work.cancelAndJoin(executionWorkName(sessionId))
    }

    companion object {
        // Work queued under these names stays queued across app updates, so they never change
        const val DISCOVERY_WORK_NAME = "source-migration-discovery"
        const val EXECUTION_WORK_NAME = "source-migration-execution"

        private const val KEY_SESSION_ID = "session_id"

        private val BACKOFF = WorkBackoff(initialDelay = 30.seconds)

        private fun discoveryWorkName(sessionId: SourceMigrationSessionId) = "$DISCOVERY_WORK_NAME-${sessionId.value}"

        private fun executionWorkName(sessionId: SourceMigrationSessionId) = "$EXECUTION_WORK_NAME-${sessionId.value}"

        private fun inputOf(sessionId: SourceMigrationSessionId) = mapOf(KEY_SESSION_ID to sessionId.value)

        /** The session that discovery or execution with [input] runs for. */
        fun sessionOf(input: Map<String, String>): SourceMigrationSessionId? =
            input[KEY_SESSION_ID]?.let(::SourceMigrationSessionId)
    }
}
