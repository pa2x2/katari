package app.katari.desktop.migration

import app.katari.desktop.work.ExistingWorkPolicy
import app.katari.desktop.work.InProcessWork
import app.katari.desktop.work.InProcessWorkRequest
import app.katari.desktop.work.ResumableWork
import app.katari.sourcemigration.discovery.SourceMigrationDiscoveryRunner
import app.katari.sourcemigration.execution.SourceMigrationExecutionRunner
import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import app.katari.sourcemigration.work.SourceMigrationWork
import app.katari.sourcemigration.work.SourceMigrationWork.Companion.DISCOVERY_WORK_NAME
import app.katari.sourcemigration.work.SourceMigrationWork.Companion.EXECUTION_WORK_NAME
import app.katari.sourcemigration.work.SourceMigrationWork.Companion.discoveryWorkName
import app.katari.sourcemigration.work.SourceMigrationWork.Companion.executionWorkName
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/** A session's discovery and execution as [InProcessWork], one of each per session. */
@Inject
@SingleIn(AppScope::class)
class InProcessSourceMigrationWork(
    private val work: InProcessWork,
    private val discovery: SourceMigrationDiscoveryRunner,
    private val execution: SourceMigrationExecutionRunner,
) : SourceMigrationWork, ResumableWork {
    override val kinds: Set<String> = setOf(DISCOVERY_WORK_NAME, EXECUTION_WORK_NAME)

    override fun startDiscovery(sessionId: SourceMigrationSessionId) {
        work.enqueue(
            discoveryWorkName(sessionId),
            ExistingWorkPolicy.Replace,
            InProcessWorkRequest(
                resumeAs = DISCOVERY_WORK_NAME,
                input = mapOf(KEY_SESSION_ID to sessionId.value),
                requiresNetwork = true,
                backoff = SourceMigrationWork.BACKOFF,
            ) { discovery.run(sessionId) },
        )
    }

    override fun stopDiscovery(sessionId: SourceMigrationSessionId) {
        work.cancel(discoveryWorkName(sessionId))
    }

    override fun startExecution(sessionId: SourceMigrationSessionId) {
        work.enqueue(
            executionWorkName(sessionId),
            ExistingWorkPolicy.Replace,
            InProcessWorkRequest(
                resumeAs = EXECUTION_WORK_NAME,
                input = mapOf(KEY_SESSION_ID to sessionId.value),
                backoff = SourceMigrationWork.BACKOFF,
            ) { execution.run(sessionId) },
        )
    }

    override fun stopExecution(sessionId: SourceMigrationSessionId) {
        work.cancel(executionWorkName(sessionId))
    }

    override suspend fun stopSession(sessionId: SourceMigrationSessionId) {
        work.cancelAndJoin(discoveryWorkName(sessionId))
        work.cancelAndJoin(executionWorkName(sessionId))
    }

    override suspend fun resume(kind: String, input: Map<String, String>) {
        val sessionId = input[KEY_SESSION_ID]?.let(::SourceMigrationSessionId) ?: return
        when (kind) {
            DISCOVERY_WORK_NAME -> startDiscovery(sessionId)
            EXECUTION_WORK_NAME -> startExecution(sessionId)
        }
    }

    private companion object {
        const val KEY_SESSION_ID = "session_id"
    }
}
