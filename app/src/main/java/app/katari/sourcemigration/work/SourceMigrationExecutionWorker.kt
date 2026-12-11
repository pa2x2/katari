package app.katari.sourcemigration.work

import android.content.Context
import android.content.pm.ServiceInfo
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import app.katari.android.di.appGraph
import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import eu.kanade.tachiyomi.util.system.toResult

class SourceMigrationExecutionWorker(
    private val context: Context,
    workerParameters: WorkerParameters,
) : CoroutineWorker(context, workerParameters) {
    private val runner = context.appGraph.sourceMigrationExecutionRunner
    private val notifier = context.appGraph.sourceMigrationNotifier

    override suspend fun doWork(): Result {
        val sessionId = inputData.getString(KEY_SESSION_ID)
            ?.let(::SourceMigrationSessionId)
            ?: return Result.failure()
        var runningInForeground = false
        suspend fun ensureForegroundWhenScreenIsHidden() {
            if (!runningInForeground && !context.appGraph.sourceMigrationReviewVisibility.isShown(sessionId)) {
                setForegroundSafely()
                runningInForeground = true
            }
        }
        ensureForegroundWhenScreenIsHidden()
        return runner.run(sessionId, ::ensureForegroundWhenScreenIsHidden).toResult()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val sessionId = inputData.getString(KEY_SESSION_ID)
            ?.let(::SourceMigrationSessionId)
            ?: SourceMigrationSessionId(id.toString())
        return context.appGraph.notificationPoster.foreground(
            SourceMigrationNotifier.progressKey(sessionId),
            notifier.executionProgress(sessionId, 0, 0),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
    }

    companion object {
        const val KEY_SESSION_ID = "session_id"
    }
}
