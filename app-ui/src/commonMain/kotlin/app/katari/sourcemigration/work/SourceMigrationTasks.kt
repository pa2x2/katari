package app.katari.sourcemigration.work

import app.katari.core.work.BackgroundRun
import app.katari.core.work.BackgroundTask
import app.katari.core.work.WorkOutcome
import app.katari.sourcemigration.discovery.SourceMigrationDiscoveryRunner
import app.katari.sourcemigration.execution.SourceMigrationExecutionRunner
import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.StringKey

/** Finds candidates for a session's entries. */
@Inject
@ContributesIntoMap(AppScope::class)
@StringKey(SourceMigrationWork.DISCOVERY_WORK_NAME)
class SourceMigrationDiscoveryTask(
    private val runner: SourceMigrationDiscoveryRunner,
    private val visibility: SourceMigrationReviewVisibility,
) : BackgroundTask {
    override suspend fun run(run: BackgroundRun): WorkOutcome {
        val sessionId = SourceMigrationWork.sessionOf(run.input) ?: return WorkOutcome.Failed
        val foreground = ForegroundWhileHidden(run, sessionId, visibility)
        foreground.ensure()
        return runner.run(sessionId, foreground::ensure)
    }
}

/** Migrates a session's planned entries. */
@Inject
@ContributesIntoMap(AppScope::class)
@StringKey(SourceMigrationWork.EXECUTION_WORK_NAME)
class SourceMigrationExecutionTask(
    private val runner: SourceMigrationExecutionRunner,
    private val visibility: SourceMigrationReviewVisibility,
) : BackgroundTask {
    override suspend fun run(run: BackgroundRun): WorkOutcome {
        val sessionId = SourceMigrationWork.sessionOf(run.input) ?: return WorkOutcome.Failed
        return runner.run(sessionId, ForegroundWhileHidden(run, sessionId, visibility)::ensure)
    }
}

/** Moves [run] to the foreground once the session's review, which shows the progress itself, doesn't show. */
private class ForegroundWhileHidden(
    private val run: BackgroundRun,
    private val sessionId: SourceMigrationSessionId,
    private val visibility: SourceMigrationReviewVisibility,
) {
    private var isInForeground = false

    suspend fun ensure() {
        if (isInForeground || visibility.isShown(sessionId)) return
        run.goForeground()
        isInForeground = true
    }
}
