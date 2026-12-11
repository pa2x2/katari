package app.katari.desktop.backup

import app.katari.backup.notification.BackupNotifier
import app.katari.desktop.work.ExistingWorkPolicy
import app.katari.desktop.work.InProcessWork
import app.katari.desktop.work.InProcessWorkRequest
import app.katari.desktop.work.ResumableWork
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreInput
import eu.kanade.tachiyomi.data.backup.restore.BackupRestorer
import tachiyomi.domain.backup.model.RestoreOptions
import tachiyomi.domain.backup.service.BackupRestoreRunner
import tachiyomi.domain.backup.service.BackupRestoreRunner.Companion.WORK_NAME
import tachiyomi.domain.storage.DocumentUri

/**
 * Restores backups as [InProcessWork], one at a time, so leaving the screen that started a restore doesn't stop it.
 * The restorer tells its progress and how it ended through [notifier].
 */
@Inject
@SingleIn(AppScope::class)
class DesktopBackupRestoreRunner(
    private val work: InProcessWork,
    private val restorerFactory: BackupRestorer.Factory,
    private val notifier: BackupNotifier,
) : BackupRestoreRunner, ResumableWork {
    override val kinds: Set<String> = setOf(WORK_NAME)

    override suspend fun isRunning(): Boolean = work.currentWorks(WORK_NAME).any { it.isRunning }

    override fun start(uri: DocumentUri, options: RestoreOptions, sync: Boolean) {
        work.enqueue(
            WORK_NAME,
            ExistingWorkPolicy.Keep,
            InProcessWorkRequest(resumeAs = WORK_NAME, input = BackupRestoreInput(uri, options, sync).encode()) {
                restorerFactory.create(notifier, sync).restore(uri, options)
            },
        )
    }

    override fun stop() = work.cancel(WORK_NAME)

    override suspend fun resume(kind: String, input: Map<String, String>) {
        BackupRestoreInput.decode(input)?.let { start(it.uri, it.options, it.sync) }
    }
}
