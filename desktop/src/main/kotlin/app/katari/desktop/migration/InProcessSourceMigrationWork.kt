package app.katari.desktop.migration

import app.katari.desktop.work.ExistingWorkPolicy
import app.katari.desktop.work.InProcessWork
import app.katari.desktop.work.InProcessWorkRequest
import app.katari.desktop.work.ResumableWork
import app.katari.sourcemigration.discovery.SourceMigrationDiscoveryRunResult
import app.katari.sourcemigration.discovery.SourceMigrationDiscoveryRunner
import app.katari.sourcemigration.execution.SourceMigrationExecutionRunResult
import app.katari.sourcemigration.execution.SourceMigrationExecutionRunner
import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import app.katari.sourcemigration.work.SourceMigrationNotifier
import app.katari.sourcemigration.work.SourceMigrationWork
import app.katari.sourcemigration.work.SourceMigrationWork.Companion.DISCOVERY_WORK_NAME
import app.katari.sourcemigration.work.SourceMigrationWork.Companion.EXECUTION_WORK_NAME
import app.katari.sourcemigration.work.SourceMigrationWork.Companion.discoveryWorkName
import app.katari.sourcemigration.work.SourceMigrationWork.Companion.executionWorkName
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.work.WorkOutcome

/**
 * A session's discovery and execution as [InProcessWork], one of each per session. The review and migration screens
 * show their progress from the session itself, and [notifier] shows it while they don't, as Android's workers do.
 */
@Inject
@SingleIn(AppScope::class)
class InProcessSourceMigrationWork(
    private val work: InProcessWork,
    private val discovery: SourceMigrationDiscoveryRunner,
    private val execution: SourceMigrationExecutionRunner,
    private val notifier: SourceMigrationNotifier,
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
            ) { discover(sessionId) },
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
            ) { execute(sessionId) },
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

    private suspend fun discover(sessionId: SourceMigrationSessionId): WorkOutcome = try {
        val result = discovery.run(sessionId) { completed, total ->
            notifier.showDiscoveryProgress(sessionId, completed, total)
        }
        when (result) {
            is SourceMigrationDiscoveryRunResult.ReviewRequired -> {
                notifier.showReviewReady(sessionId, result.completedItems)
                WorkOutcome.Done
            }
            SourceMigrationDiscoveryRunResult.Paused,
            SourceMigrationDiscoveryRunResult.NoWork,
            -> {
                notifier.withdraw(sessionId)
                WorkOutcome.Done
            }
            SourceMigrationDiscoveryRunResult.SessionMissing -> WorkOutcome.Failed
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        logcat(LogPriority.ERROR, error) { "Source Migration discovery failed for ${sessionId.value}" }
        WorkOutcome.RetryLater
    }

    private suspend fun execute(sessionId: SourceMigrationSessionId): WorkOutcome = try {
        val result = execution.run(sessionId) { completed, total ->
            notifier.showExecutionProgress(sessionId, completed, total)
        }
        when (result) {
            is SourceMigrationExecutionRunResult.Completed -> {
                notifier.showExecutionComplete(sessionId, result.migratedItems, result.attentionItems)
                WorkOutcome.Done
            }
            SourceMigrationExecutionRunResult.Paused,
            SourceMigrationExecutionRunResult.NoWork,
            -> {
                notifier.withdraw(sessionId)
                WorkOutcome.Done
            }
            SourceMigrationExecutionRunResult.SessionMissing -> WorkOutcome.Failed
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        logcat(LogPriority.ERROR, error) { "Source Migration execution failed for ${sessionId.value}" }
        WorkOutcome.RetryLater
    }

    private companion object {
        const val KEY_SESSION_ID = "session_id"
    }
}
