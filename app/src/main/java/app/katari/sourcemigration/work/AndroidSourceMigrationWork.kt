package app.katari.sourcemigration.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.workDataOf
import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import app.katari.sourcemigration.work.SourceMigrationWork.Companion.DISCOVERY_WORK_NAME
import app.katari.sourcemigration.work.SourceMigrationWork.Companion.EXECUTION_WORK_NAME
import app.katari.sourcemigration.work.SourceMigrationWork.Companion.discoveryWorkName
import app.katari.sourcemigration.work.SourceMigrationWork.Companion.executionWorkName
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.util.system.setBackoffCriteria
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.guava.await

/**
 * A session's discovery and execution as WorkManager work, one unique work of each per session, tagged with the
 * session so all of it can be stopped at once. Stopping work also takes its notification away.
 */
@Inject
@SingleIn(AppScope::class)
class AndroidSourceMigrationWork(
    private val context: Context,
    private val notifier: SourceMigrationNotifier,
) : SourceMigrationWork {
    override fun startDiscovery(sessionId: SourceMigrationSessionId) {
        val request = OneTimeWorkRequestBuilder<SourceMigrationDiscoveryWorker>()
            .setInputData(workDataOf(SourceMigrationDiscoveryWorker.KEY_SESSION_ID to sessionId.value))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setBackoffCriteria(SourceMigrationWork.BACKOFF)
            .addTag(DISCOVERY_WORK_NAME)
            .addTag(sessionTag(sessionId))
            .build()
        context.workManager.enqueueUniqueWork(
            discoveryWorkName(sessionId),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    override fun stopDiscovery(sessionId: SourceMigrationSessionId) {
        context.workManager.cancelUniqueWork(discoveryWorkName(sessionId))
        notifier.withdraw(sessionId)
    }

    override fun startExecution(sessionId: SourceMigrationSessionId) {
        val request = OneTimeWorkRequestBuilder<SourceMigrationExecutionWorker>()
            .setInputData(workDataOf(SourceMigrationExecutionWorker.KEY_SESSION_ID to sessionId.value))
            .setBackoffCriteria(SourceMigrationWork.BACKOFF)
            .addTag(EXECUTION_WORK_NAME)
            .addTag(sessionTag(sessionId))
            .build()
        context.workManager.enqueueUniqueWork(
            executionWorkName(sessionId),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    override fun stopExecution(sessionId: SourceMigrationSessionId) {
        context.workManager.cancelUniqueWork(executionWorkName(sessionId))
        notifier.withdraw(sessionId)
    }

    override suspend fun stopSession(sessionId: SourceMigrationSessionId) {
        context.workManager.cancelAllWorkByTag(sessionTag(sessionId)).result.await()
        notifier.withdraw(sessionId)
    }

    private companion object {
        fun sessionTag(sessionId: SourceMigrationSessionId) = "source-migration-${sessionId.value}"
    }
}
