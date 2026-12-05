package eu.kanade.tachiyomi.data.backup

import android.app.Notification
import android.content.Context
import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import app.katari.notification.AppNotificationKind
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.data.backup.create.BackupCreationProgress
import eu.kanade.tachiyomi.data.backup.destination.BackupDestination
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreReporter
import eu.kanade.tachiyomi.data.notification.NotificationReceiver
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.util.storage.getUriCompat
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.notify
import tachiyomi.core.common.storage.StorageFileResolver
import tachiyomi.domain.storage.DocumentUri
import tachiyomi.i18n.*
import tachiyomi.i18n.context.pluralStringResource
import tachiyomi.i18n.context.stringResource
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import app.katari.icons.materialsymbols.R as MaterialSymbolsR

@Inject
class BackupNotifier(
    private val context: Context,
    private val preferences: SecurityPreferences,
    private val storageFiles: StorageFileResolver,
) : BackupRestoreReporter {
    private val progressNotificationBuilder = context.notificationBuilder(
        AppNotificationKind.BACKUP_RESTORE_PROGRESS.id,
    ) {
        setLargeIcon(BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher))
        setSmallIcon(R.drawable.ic_katari)
        setAutoCancel(false)
        setOngoing(true)
        setOnlyAlertOnce(true)
    }

    private val completeNotificationBuilder = context.notificationBuilder(
        AppNotificationKind.BACKUP_RESTORE_COMPLETE.id,
    ) {
        setLargeIcon(BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher))
        setSmallIcon(R.drawable.ic_katari)
        setAutoCancel(false)
    }

    private fun NotificationCompat.Builder.show(id: Int) {
        context.notify(id, build())
    }

    private var lastEntriesProgressAt = 0L

    fun backupProgressNotification(progress: BackupCreationProgress): Notification {
        return with(progressNotificationBuilder) {
            setContentTitle(context.stringResource(MR.strings.creating_backup))
            when (progress) {
                BackupCreationProgress.Preparing -> {
                    setContentText(null)
                    setProgress(0, 0, true)
                }
                is BackupCreationProgress.Entries -> {
                    setContentText(
                        context.stringResource(
                            MR.strings.creating_backup_entries_progress,
                            progress.backedUp,
                            progress.total,
                        ),
                    )
                    setProgress(progress.total, progress.backedUp, false)
                }
                BackupCreationProgress.Saving -> {
                    setContentText(context.stringResource(MR.strings.creating_backup_saving))
                    setProgress(0, 0, true)
                }
            }
            build()
        }
    }

    fun showBackupProgress(progress: BackupCreationProgress) {
        if (progress is BackupCreationProgress.Entries && progress.backedUp in 1..<progress.total) {
            // The system drops updates from apps posting more than about 5 per second, which could swallow the
            // following stage change, so intermediate counts are spaced out.
            val now = SystemClock.elapsedRealtime()
            if (now - lastEntriesProgressAt < ENTRIES_PROGRESS_INTERVAL_MS) return
            lastEntriesProgressAt = now
        }
        context.notify(Notifications.ID_BACKUP_PROGRESS, backupProgressNotification(progress))
    }

    fun showBackupError(error: String?) {
        context.cancelNotification(Notifications.ID_BACKUP_PROGRESS)

        with(completeNotificationBuilder) {
            setContentTitle(context.stringResource(MR.strings.creating_backup_error))
            setContentText(error)

            show(Notifications.ID_BACKUP_COMPLETE)
        }
    }

    fun showBackupComplete(location: DocumentUri) {
        context.cancelNotification(Notifications.ID_BACKUP_PROGRESS)
        val file = storageFiles.fromUri(location.value)

        with(completeNotificationBuilder) {
            setContentTitle(context.stringResource(MR.strings.backup_created))
            setContentText(file?.displayablePath ?: location.value)

            clearActions()
            addAction(
                MaterialSymbolsR.drawable.rounded_share,
                context.stringResource(MR.strings.action_share),
                NotificationReceiver.shareBackupPendingActivity(context, location.value.toUri()),
            )

            show(Notifications.ID_BACKUP_COMPLETE)
        }
    }

    /** A backup the user made got to a backup destination, named [destination]. */
    fun showBackupSaved(destination: String) {
        context.cancelNotification(Notifications.ID_BACKUP_PROGRESS)

        with(completeNotificationBuilder) {
            setContentTitle(context.stringResource(MR.strings.backup_created))
            setContentText(context.stringResource(MR.strings.backup_saved_to, destination))
            clearActions()

            show(Notifications.ID_BACKUP_COMPLETE)
        }
    }

    /** An automatic backup didn't get to [destination] for [message]; the notification opens the destination's page. */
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
    fun withdrawDestinationNotice(destination: BackupDestination) {
        NotificationManagerCompat.from(context).cancel(destination.id, Notifications.ID_BACKUP_DESTINATION)
    }

    // One per destination, each replacing its own last one
    private fun showDestinationNotice(destination: BackupDestination, title: String, text: String?) {
        val notification = context.notificationBuilder(AppNotificationKind.BACKUP_RESTORE_COMPLETE.id) {
            setLargeIcon(BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher))
            setSmallIcon(R.drawable.ic_katari)
            setContentTitle(title)
            setContentText(text)
            setContentIntent(BackupNavigation.pendingIntent(context, destination.id))
            setAutoCancel(true)
        }.build()
        context.notify(
            listOf(
                NotificationManagerCompat.NotificationWithIdAndTag(
                    destination.id,
                    Notifications.ID_BACKUP_DESTINATION,
                    notification,
                ),
            ),
        )
    }

    fun showRestoreProgress(
        content: String = "",
        progress: Int = 0,
        maxAmount: Int = 100,
        sync: Boolean = false,
    ): NotificationCompat.Builder {
        val builder = with(progressNotificationBuilder) {
            val contentTitle = if (sync) {
                context.stringResource(MR.strings.syncing_library)
            } else {
                context.stringResource(MR.strings.restoring_backup)
            }
            setContentTitle(contentTitle)

            if (!preferences.hideNotificationContent.get()) {
                setContentText(content)
            }

            setProgress(maxAmount, progress, false)
            setOnlyAlertOnce(true)

            clearActions()
            addAction(
                MaterialSymbolsR.drawable.rounded_close,
                context.stringResource(MR.strings.action_cancel),
                NotificationReceiver.cancelRestorePendingBroadcast(context, Notifications.ID_RESTORE_PROGRESS),
            )
        }

        builder.show(Notifications.ID_RESTORE_PROGRESS)

        return builder
    }

    override fun onRestoreProgress(content: String, progress: Int, maxAmount: Int, sync: Boolean) {
        val _ = showRestoreProgress(content, progress, maxAmount, sync)
    }

    fun showRestoreError(error: String?) {
        context.cancelNotification(Notifications.ID_RESTORE_PROGRESS)

        with(completeNotificationBuilder) {
            setContentTitle(context.stringResource(MR.strings.restoring_backup_error))
            setContentText(error)

            show(Notifications.ID_RESTORE_COMPLETE)
        }
    }

    override fun onRestoreComplete(
        time: Long,
        errorCount: Int,
        path: String?,
        file: String?,
        sync: Boolean,
        restoredProfileNames: List<String>,
    ) {
        val contentTitle = if (sync) {
            context.stringResource(MR.strings.library_sync_complete)
        } else {
            context.stringResource(MR.strings.restore_completed)
        }

        context.cancelNotification(Notifications.ID_RESTORE_PROGRESS)

        val timeString = context.stringResource(
            MR.strings.restore_duration,
            time.milliseconds.inWholeMinutes,
            time.milliseconds.inWholeSeconds - (time.milliseconds.inWholeMinutes * 60),
        )

        val message = context.pluralStringResource(
            MR.plurals.restore_completed_message,
            errorCount,
            timeString,
            errorCount,
        )
        with(completeNotificationBuilder) {
            setContentTitle(contentTitle)
            setContentText(message)
            setStyle(
                restoredProfileNames.takeIf { it.isNotEmpty() }?.let { names ->
                    val profilesLine = context.stringResource(
                        MR.strings.restore_completed_profiles,
                        names.joinToString(),
                    )
                    NotificationCompat.BigTextStyle().bigText("$message\n$profilesLine")
                },
            )

            clearActions()
            if (errorCount > 0 && !path.isNullOrEmpty() && !file.isNullOrEmpty()) {
                val destFile = File(path, file)
                val uri = destFile.getUriCompat(context)

                val errorLogIntent = NotificationReceiver.openErrorLogPendingActivity(context, uri)
                setContentIntent(errorLogIntent)
                addAction(
                    MaterialSymbolsR.drawable.rounded_filled_folder,
                    context.stringResource(PlatformStrings.action_show_errors),
                    errorLogIntent,
                )
            }

            show(Notifications.ID_RESTORE_COMPLETE)
        }
    }
}

private const val ENTRIES_PROGRESS_INTERVAL_MS = 500L
