package app.katari.backup.notification

import app.katari.core.platform.PlatformContext
import app.katari.notification.AppNotificationKind
import app.katari.platform.presentation.platformPresentation
import app.katari.ui.notification.AppNotification
import app.katari.ui.notification.NotificationAction
import app.katari.ui.notification.NotificationKey
import app.katari.ui.notification.NotificationPoster
import app.katari.ui.notification.NotificationProgress
import app.katari.ui.notification.NotificationResponse
import app.katari.ui.notification.NotificationUrgency
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.data.backup.create.BackupCreationProgress
import eu.kanade.tachiyomi.data.backup.destination.BackupDestination
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreReporter
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import tachiyomi.core.common.storage.StorageFileResolver
import tachiyomi.domain.backup.service.BackupRestoreRunner
import tachiyomi.domain.storage.DocumentUri
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * The notifications of backups and restores: the progress while one runs, replaced in place, and how it ended. A
 * restore's progress can cancel it, one that ended with errors opens their list, and a backup the user made can be
 * shared where the platform has a share sheet. An automatic backup that didn't get to a destination has a notice of
 * its own per destination, which opens the destination's page.
 */
@Inject
@SingleIn(AppScope::class)
class BackupNotifier(
    private val context: PlatformContext,
    private val notifications: NotificationPoster,
    private val securityPreferences: SecurityPreferences,
    private val storageFiles: StorageFileResolver,
    // Lazy: the runner restores through this notifier, so each needs the other
    private val restoreRunner: Lazy<BackupRestoreRunner>,
) : BackupRestoreReporter {
    private var lastEntriesProgress: TimeSource.Monotonic.ValueTimeMark? = null

    fun backupProgress(progress: BackupCreationProgress): AppNotification {
        val (text, shownProgress) = when (progress) {
            BackupCreationProgress.Preparing -> null to NotificationProgress(0, 0)
            is BackupCreationProgress.Entries ->
                context.stringResource(
                    MR.strings.creating_backup_entries_progress,
                    progress.backedUp,
                    progress.total,
                ) to NotificationProgress(progress.backedUp, progress.total)
            BackupCreationProgress.Saving ->
                context.stringResource(MR.strings.creating_backup_saving) to NotificationProgress(0, 0)
        }
        return AppNotification(
            kind = AppNotificationKind.BACKUP_RESTORE_PROGRESS,
            title = context.stringResource(MR.strings.creating_backup),
            body = text,
            progress = shownProgress,
            urgency = NotificationUrgency.Low,
        )
    }

    @Synchronized
    fun showBackupProgress(progress: BackupCreationProgress) {
        if (progress is BackupCreationProgress.Entries && progress.backedUp in 1..<progress.total) {
            val last = lastEntriesProgress
            if (last != null && last.elapsedNow() < PROGRESS_INTERVAL) return
            lastEntriesProgress = TimeSource.Monotonic.markNow()
        }
        notifications.post(BACKUP_PROGRESS, backupProgress(progress))
    }

    fun withdrawBackupProgress() = notifications.withdraw(BACKUP_PROGRESS)

    fun showBackupComplete(location: DocumentUri) {
        withdrawBackupProgress()
        notifications.post(
            BACKUP_COMPLETE,
            AppNotification(
                kind = AppNotificationKind.BACKUP_RESTORE_COMPLETE,
                title = context.stringResource(MR.strings.backup_created),
                body = storageFiles.fromUri(location.value)?.displayablePath ?: location.value,
                actions = listOf(
                    NotificationAction(
                        context.stringResource(MR.strings.action_share),
                        NotificationResponse.Share(location.value, BACKUP_MIME_TYPE),
                    ),
                ),
            ),
        )
    }

    /** A backup the user made got to a backup destination, named [destination]. */
    fun showBackupSaved(destination: String) {
        withdrawBackupProgress()
        notifications.post(
            BACKUP_COMPLETE,
            AppNotification(
                kind = AppNotificationKind.BACKUP_RESTORE_COMPLETE,
                title = context.stringResource(MR.strings.backup_created),
                body = context.stringResource(MR.strings.backup_saved_to, destination),
            ),
        )
    }

    fun showBackupError(error: String?) {
        withdrawBackupProgress()
        notifications.post(
            BACKUP_COMPLETE,
            AppNotification(
                kind = AppNotificationKind.BACKUP_RESTORE_COMPLETE,
                title = context.stringResource(MR.strings.creating_backup_error),
                body = error,
            ),
        )
    }

    /** An automatic backup didn't get to [destination] for [message]. */
    fun showDestinationFailed(destination: BackupDestination, message: String?) {
        val name = context.stringResource(destination.name)
        showDestinationNotice(destination, context.stringResource(MR.strings.backup_destination_failed, name), message)
    }

    /** A backup has waited long for [destination], for [reason]. */
    fun showDestinationWaiting(destination: BackupDestination, reason: StringResource) {
        val name = context.stringResource(destination.name)
        showDestinationNotice(
            destination,
            context.stringResource(MR.strings.backup_destination_waiting, name),
            context.stringResource(reason),
        )
    }

    /** A backup got to [destination], so what its notice said no longer holds. */
    fun withdrawDestinationNotice(destination: BackupDestination) = notifications.withdraw(destinationKey(destination))

    private fun showDestinationNotice(destination: BackupDestination, title: String, text: String?) {
        notifications.post(
            destinationKey(destination),
            AppNotification(
                kind = AppNotificationKind.BACKUP_RESTORE_COMPLETE,
                title = title,
                body = text,
                onClick = NotificationResponse.Open(HomeDestination.BackupDestination(destination.id)),
            ),
        )
    }

    fun restoreProgress(content: String, progress: Int, maxAmount: Int, sync: Boolean) = AppNotification(
        kind = AppNotificationKind.BACKUP_RESTORE_PROGRESS,
        title = context.stringResource(if (sync) MR.strings.syncing_library else MR.strings.restoring_backup),
        body = content.takeUnless { securityPreferences.hideNotificationContent.get() },
        progress = NotificationProgress(progress, maxAmount),
        urgency = NotificationUrgency.Low,
        actions = listOf(
            NotificationAction(
                context.stringResource(MR.strings.action_cancel),
                NotificationResponse.Run { restoreRunner.value.stop() },
            ),
        ),
    )

    override fun onRestoreProgress(content: String, progress: Int, maxAmount: Int, sync: Boolean) {
        notifications.post(RESTORE_PROGRESS, restoreProgress(content, progress, maxAmount, sync))
    }

    fun withdrawRestoreProgress() = notifications.withdraw(RESTORE_PROGRESS)

    override fun onRestoreComplete(
        time: Long,
        errorCount: Int,
        path: String?,
        file: String?,
        sync: Boolean,
        restoredProfileNames: List<String>,
    ) {
        withdrawRestoreProgress()
        val duration = time.milliseconds
        val timeString = context.stringResource(
            MR.strings.restore_duration,
            duration.inWholeMinutes,
            duration.inWholeSeconds - duration.inWholeMinutes * 60,
        )
        val message = context.pluralStringResource(
            MR.plurals.restore_completed_message,
            errorCount,
            timeString,
            errorCount,
        )
        val profiles = restoredProfileNames.takeIf { it.isNotEmpty() }
            ?.let { context.stringResource(MR.strings.restore_completed_profiles, it.joinToString()) }
        val errorLog = if (errorCount > 0 && !path.isNullOrEmpty() && !file.isNullOrEmpty()) {
            NotificationResponse.OpenFile(File(path, file).path, ERROR_LOG_MIME_TYPE)
        } else {
            null
        }
        notifications.post(
            RESTORE_COMPLETE,
            AppNotification(
                kind = AppNotificationKind.BACKUP_RESTORE_COMPLETE,
                title = context.stringResource(
                    if (sync) MR.strings.library_sync_complete else MR.strings.restore_completed,
                ),
                body = listOfNotNull(message, profiles).joinToString("\n"),
                onClick = errorLog,
                actions = listOfNotNull(
                    errorLog?.let {
                        NotificationAction(context.stringResource(platformPresentation.showErrorsLabel), it)
                    },
                ),
            ),
        )
    }

    fun showRestoreError(error: String?) {
        withdrawRestoreProgress()
        notifications.post(
            RESTORE_COMPLETE,
            AppNotification(
                kind = AppNotificationKind.BACKUP_RESTORE_COMPLETE,
                title = context.stringResource(MR.strings.restoring_backup_error),
                body = error,
            ),
        )
    }

    companion object {
        val BACKUP_PROGRESS = NotificationKey("backup-progress")
        val RESTORE_PROGRESS = NotificationKey("restore-progress")
        private val BACKUP_COMPLETE = NotificationKey("backup-complete")
        private val RESTORE_COMPLETE = NotificationKey("restore-complete")
        private fun destinationKey(destination: BackupDestination) =
            NotificationKey("backup-destination", destination.id)

        private const val BACKUP_MIME_TYPE = "application/x-protobuf+gzip"
        private const val ERROR_LOG_MIME_TYPE = "text/plain"

        // The system drops updates from apps posting more than about 5 a second, which could swallow the following
        // stage change, and a desktop's notification server is called for each
        private val PROGRESS_INTERVAL = 500.milliseconds
    }
}
