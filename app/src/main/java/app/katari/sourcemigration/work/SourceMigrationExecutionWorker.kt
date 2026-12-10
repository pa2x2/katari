package app.katari.sourcemigration.work

import android.content.Context
import android.content.pm.ServiceInfo
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.katari.android.di.appGraph
import app.katari.sourcemigration.execution.SourceMigrationExecutionRunResult
import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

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
        return try {
            when (
                val result = runner.run(sessionId) { completed, total ->
                    ensureForegroundWhenScreenIsHidden()
                    setProgress(workDataOf(KEY_COMPLETED to completed, KEY_TOTAL to total))
                    notifier.showExecutionProgress(sessionId, completed, total)
                }
            ) {
                is SourceMigrationExecutionRunResult.Completed -> {
                    notifier.showExecutionComplete(sessionId, result.migratedItems, result.attentionItems)
                    Result.success()
                }
                SourceMigrationExecutionRunResult.Paused,
                SourceMigrationExecutionRunResult.NoWork,
                -> {
                    notifier.withdraw(sessionId)
                    Result.success()
                }
                SourceMigrationExecutionRunResult.SessionMissing -> Result.failure()
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            logcat(LogPriority.ERROR, error) { "Source Migration execution failed for ${sessionId.value}" }
            Result.retry()
        }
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
        const val KEY_COMPLETED = "completed"
        const val KEY_TOTAL = "total"
    }
}
