package eu.kanade.tachiyomi.data.backup.restore

import app.katari.core.work.BackgroundRun
import app.katari.core.work.BackgroundTask
import app.katari.core.work.BackgroundWork
import app.katari.core.work.BackgroundWorkRequest
import app.katari.core.work.ExistingWorkPolicy
import app.katari.core.work.WorkOutcome
import app.katari.core.work.isRunning
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.StringKey
import tachiyomi.domain.backup.model.RestoreOptions
import tachiyomi.domain.backup.service.BackupRestoreRunner
import tachiyomi.domain.backup.service.BackupRestoreRunner.Companion.WORK_NAME
import tachiyomi.domain.storage.DocumentUri

/** Restores backups as [BackgroundWork], one at a time, so leaving the screen that started one doesn't stop it. */
@Inject
@ContributesBinding(AppScope::class)
class WorkBackupRestoreRunner(private val work: BackgroundWork) : BackupRestoreRunner {
    override suspend fun isRunning(): Boolean = work.isRunning(WORK_NAME)

    override fun start(uri: DocumentUri, options: RestoreOptions, sync: Boolean) {
        val request = BackgroundWorkRequest(
            kind = WORK_NAME,
            input = BackupRestoreInput(uri, options, sync).encode(),
        )
        work.enqueue(WORK_NAME, ExistingWorkPolicy.Keep, request)
    }

    override fun stop() = work.cancel(WORK_NAME)
}

/** Restores the backup a run was queued with. */
@Inject
@ContributesIntoMap(AppScope::class)
@StringKey(WORK_NAME)
class BackupRestoreTask(
    private val restorers: BackupRestorer.Factory,
    private val reporter: BackupRestoreReporter,
) : BackgroundTask {
    override suspend fun run(run: BackgroundRun): WorkOutcome {
        val input = BackupRestoreInput.decode(run.input) ?: return WorkOutcome.Failed
        run.goForeground()
        return restorers.create(reporter, input.sync).restore(input.uri, input.options)
    }
}
