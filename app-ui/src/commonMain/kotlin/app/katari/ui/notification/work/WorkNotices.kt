package app.katari.ui.notification.work

import app.katari.backup.notification.BackupNotifier
import app.katari.entry.interactions.chapterwork.EntryChapterWorkNotificationPresenter
import app.katari.entry.interactions.download.EntryDownloadWorkController
import app.katari.sourcemigration.work.SourceMigrationNotifier
import app.katari.sourcemigration.work.SourceMigrationWork
import app.katari.sync.client.localsource.send.LocalSendingProgress
import app.katari.sync.client.status.SyncStatusFlow
import app.katari.sync.client.trigger.SyncBackgroundWork
import app.katari.sync.ui.notice.SyncNotifications
import app.katari.ui.notification.AppNotification
import app.katari.ui.notification.NotificationKey
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.create.BackupCreationProgress
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreInput
import eu.kanade.tachiyomi.data.library.LibraryUpdateInput
import eu.kanade.tachiyomi.data.library.MetadataUpdateTask
import eu.kanade.tachiyomi.data.library.notification.LibraryUpdateNotifier
import eu.kanade.tachiyomi.data.library.queue.LibraryUpdateWorkChain
import eu.kanade.tachiyomi.ui.download.notification.PostedChapterWorkNotifications
import eu.kanade.tachiyomi.ui.download.notification.PostedEntryDownloadNotifications
import kotlinx.coroutines.flow.first
import tachiyomi.domain.backup.service.BackupCreateSchedule
import tachiyomi.domain.backup.service.BackupRestoreRunner
import tachiyomi.domain.library.service.MetadataUpdateRunner

/**
 * The notification each kind of background work runs under, for platforms that let long work go on only under one:
 * what shows as the work goes to the foreground, under the key its progress posts to, which then replaces it.
 */
@Inject
class WorkNotices(
    private val backups: BackupNotifier,
    private val libraryUpdates: LibraryUpdateNotifier,
    private val migrations: SourceMigrationNotifier,
    private val downloads: PostedEntryDownloadNotifications,
    private val chapterWork: PostedChapterWorkNotifications,
    private val sync: SyncNotifications,
    private val syncStatus: SyncStatusFlow,
    private val localSending: LocalSendingProgress,
) {
    /** Null for work that never goes to the foreground, and for input that names nothing to show. */
    suspend fun of(kind: String, input: Map<String, String>): Pair<NotificationKey, AppNotification>? = when (kind) {
        BackupCreateSchedule.AUTOMATIC_WORK_NAME, BackupCreateSchedule.MANUAL_WORK_NAME ->
            BackupNotifier.BACKUP_PROGRESS to backups.backupProgress(BackupCreationProgress.Preparing)
        BackupRestoreRunner.WORK_NAME -> {
            val isSync = BackupRestoreInput.decode(input)?.sync ?: false
            BackupNotifier.RESTORE_PROGRESS to backups.restoreProgress("", 0, 100, isSync)
        }
        LibraryUpdateWorkChain.WORK_NAME -> LibraryUpdateInput.profileIdOf(input)
            ?.let { LibraryUpdateNotifier.PROGRESS to libraryUpdates.startingProgress(it) }
        MetadataUpdateRunner.WORK_NAME -> MetadataUpdateTask.profileIdOf(input)
            ?.let { LibraryUpdateNotifier.PROGRESS to libraryUpdates.startingMetadataProgress(it) }
        SourceMigrationWork.DISCOVERY_WORK_NAME -> SourceMigrationWork.sessionOf(input)
            ?.let { SourceMigrationNotifier.progressKey(it) to migrations.discoveryProgress(it, 0, 0) }
        SourceMigrationWork.EXECUTION_WORK_NAME -> SourceMigrationWork.sessionOf(input)
            ?.let { SourceMigrationNotifier.progressKey(it) to migrations.executionProgress(it, 0, 0) }
        EntryDownloadWorkController.WORK_NAME -> PostedEntryDownloadNotifications.PROGRESS to downloads.starting()
        EntryChapterWorkNotificationPresenter.WORK_NAME ->
            PostedChapterWorkNotifications.PROGRESS to chapterWork.starting()
        SyncBackgroundWork.LONG_RUN_WORK_NAME ->
            SyncNotifications.LONG_RUN to sync.longRun(syncStatus.status().first())
        SyncBackgroundWork.LOCAL_TITLES_WORK_NAME ->
            SyncNotifications.LOCAL_TITLES to sync.localTitles(localSending.changes().first())
        else -> null
    }
}
