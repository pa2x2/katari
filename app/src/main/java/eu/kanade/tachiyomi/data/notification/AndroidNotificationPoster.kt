package eu.kanade.tachiyomi.data.notification

import android.app.Application
import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.work.ForegroundInfo
import app.katari.core.metro.AppCoroutineScope
import app.katari.notification.AppNotificationKind
import app.katari.notification.LibraryUpdatesNotificationKind
import app.katari.notification.NotificationKind
import app.katari.ui.notification.AppNotification
import app.katari.ui.notification.NotificationKey
import app.katari.ui.notification.NotificationPoster
import app.katari.ui.notification.NotificationResponse
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.main.homeDestinationIntent
import eu.kanade.tachiyomi.util.storage.getUriCompat
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.notify
import eu.kanade.tachiyomi.util.system.toShareIntent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import app.katari.icons.materialsymbols.R as MaterialSymbolsR
import eu.kanade.tachiyomi.BuildConfig.APPLICATION_ID as ID

/**
 * Posts the app's notifications in the channel of their kind, each under an id its key decides. A tag goes into the
 * id rather than Android's tag, as a foreground service's notification has an id only.
 *
 * Opening a destination survives the app's process, as the intent carries it. Running something is answered by this
 * process only, which is what a notification that runs something shows work of: once the process is gone, so is the
 * work, and the notification answers nothing.
 */
@Inject
@SingleIn(AppScope::class)
class AndroidNotificationPoster(
    private val application: Application,
    @AppCoroutineScope private val scope: CoroutineScope,
) : NotificationPoster {
    // What each answer of a shown notification runs, by its request code
    private val answers = ConcurrentHashMap<Int, NotificationResponse>()

    override fun post(key: NotificationKey, notification: AppNotification) {
        val id = idOf(key)
        application.notify(id, build(id, notification))
    }

    override fun withdraw(key: NotificationKey) {
        val id = idOf(key)
        forget(id)
        NotificationManagerCompat.from(application).cancel(id)
    }

    /** What has work of [serviceType] run in the foreground, showing [notification] under [key] while it runs. */
    fun foreground(key: NotificationKey, notification: AppNotification, serviceType: Int): ForegroundInfo {
        val id = idOf(key)
        return ForegroundInfo(id, build(id, notification), serviceType)
    }

    private fun build(id: Int, notification: AppNotification): Notification {
        forget(id)
        notification.onClick?.let { answers[requestCode(id, CLICK)] = it }
        notification.actions.forEachIndexed { index, action -> answers[requestCode(id, index)] = action.response }
        return application.notificationBuilder(notification.kind.id) {
            setSmallIcon(iconOf(notification.kind))
            setContentTitle(notification.title)
            notification.body?.let {
                setContentText(it)
                setStyle(NotificationCompat.BigTextStyle().bigText(it))
            }
            notification.progress?.let { setProgress(it.total, it.done, it.total == 0) }
            setOngoing(notification.isOngoing)
            setOnlyAlertOnce(notification.isOngoing)
            setAutoCancel(!notification.isOngoing)
            notification.timeout?.let { setTimeoutAfter(it.inWholeMilliseconds) }
            notification.onClick?.let { setContentIntent(pendingIntentOf(it, requestCode(id, CLICK))) }
            notification.actions.forEachIndexed { index, action ->
                pendingIntentOf(action.response, requestCode(id, index))?.let { addAction(0, action.label, it) }
            }
        }.build()
    }

    /** Runs the answer that [intent], of a notification this poster posted, asks for. */
    fun answer(intent: Intent) {
        when (val response = answers[intent.getIntExtra(EXTRA_REQUEST_CODE, 0)]) {
            is NotificationResponse.Run -> scope.launch { response.action() }
            is NotificationResponse.Show -> scope.launch(Dispatchers.Main) { response.action() }
            is NotificationResponse.Open,
            is NotificationResponse.OpenLink,
            is NotificationResponse.OpenFile,
            is NotificationResponse.Share,
            null,
            -> Unit
        }
    }

    private fun pendingIntentOf(response: NotificationResponse, requestCode: Int): PendingIntent? {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return when (response) {
            is NotificationResponse.Open -> homeDestinationIntent(application, response.destination)
                ?.let { PendingIntent.getActivity(application, requestCode, it, flags) }
            is NotificationResponse.OpenLink ->
                PendingIntent.getActivity(
                    application,
                    requestCode,
                    Intent(Intent.ACTION_VIEW, response.url.toUri()),
                    flags,
                )
            is NotificationResponse.OpenFile ->
                PendingIntent.getActivity(
                    application,
                    requestCode,
                    Intent(Intent.ACTION_VIEW)
                        .setDataAndType(File(response.path).getUriCompat(application), response.mimeType)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                    flags,
                )
            is NotificationResponse.Share ->
                PendingIntent.getActivity(
                    application,
                    requestCode,
                    response.uri.toUri().toShareIntent(application, response.mimeType),
                    flags,
                )
            is NotificationResponse.Run -> PendingIntent.getBroadcast(
                application,
                requestCode,
                Intent(application, NotificationAnswerReceiver::class.java)
                    .setAction(ACTION_ANSWER)
                    .putExtra(EXTRA_REQUEST_CODE, requestCode),
                flags,
            )
            is NotificationResponse.Show -> PendingIntent.getActivity(
                application,
                requestCode,
                Intent(application, MainActivity::class.java)
                    .setAction(ACTION_ANSWER)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra(EXTRA_REQUEST_CODE, requestCode),
                flags,
            )
        }
    }

    private fun forget(id: Int) {
        (listOf(CLICK) + (0 until MAX_ACTIONS)).forEach { answers.remove(requestCode(id, it)) }
    }

    private fun requestCode(id: Int, answer: Int) = 31 * id + answer

    private fun idOf(key: NotificationKey): Int = EARLIER_IDS[key.name]?.invoke(key.tag)
        ?: (key.tag?.let { "${key.name}-$it" } ?: key.name).hashCode()

    private fun iconOf(kind: NotificationKind): Int = when (kind) {
        is LibraryUpdatesNotificationKind -> R.drawable.ic_katari
        is AppNotificationKind -> when (kind) {
            AppNotificationKind.LIBRARY_PROGRESS,
            AppNotificationKind.SOURCE_MIGRATION_PROGRESS,
            AppNotificationKind.SOURCE_MIGRATION_COMPLETE,
            -> MaterialSymbolsR.drawable.rounded_refresh
            AppNotificationKind.LIBRARY_ERRORS -> MaterialSymbolsR.drawable.rounded_filled_warning
            AppNotificationKind.DOWNLOAD_PROGRESS,
            AppNotificationKind.TRANSLATION_PROGRESS,
            -> android.R.drawable.stat_sys_download
            AppNotificationKind.DOWNLOAD_ERRORS -> android.R.drawable.stat_sys_warning
            AppNotificationKind.EXTENSION_UPDATES -> MaterialSymbolsR.drawable.rounded_filled_extension
            AppNotificationKind.VIDEO_PLAYBACK -> MaterialSymbolsR.drawable.rounded_filled_play_arrow
            AppNotificationKind.INCOGNITO_MODE -> MaterialSymbolsR.drawable.rounded_eyeglasses_2
            AppNotificationKind.COMMON,
            AppNotificationKind.BACKUP_RESTORE_PROGRESS,
            AppNotificationKind.BACKUP_RESTORE_COMPLETE,
            AppNotificationKind.MONTH_RECAP,
            AppNotificationKind.YEAR_RECAP,
            AppNotificationKind.SYNC,
            AppNotificationKind.SYNC_PROGRESS,
            AppNotificationKind.SYNC_CONNECTION,
            -> R.drawable.ic_katari
        }
    }

    companion object {
        const val ACTION_ANSWER = "$ID.notification.ANSWER"
        private const val EXTRA_REQUEST_CODE = "$ID.notification.REQUEST_CODE"

        private const val CLICK = -1

        // More than Android shows on a notification
        private const val MAX_ACTIONS = 4

        // The ids earlier versions posted these under, by tag, so that what one left is replaced rather than shown twice
        private val EARLIER_IDS = mapOf<String, (String?) -> Int>(
            "statistics-month-recap" to { Notifications.ID_STATISTICS_RECAP },
            "statistics-year-recap" to { Notifications.ID_STATISTICS_YEAR_RECAP },
            "extension-updates" to { Notifications.ID_EXTENSION_UPDATES },
            "extensions-auto-updated" to { Notifications.ID_EXTENSIONS_AUTO_UPDATED },
            "backup-progress" to { -501 },
            "backup-complete" to { -502 },
            "restore-progress" to { -503 },
            "restore-complete" to { -504 },
            "backup-extensions" to { Notifications.ID_RESTORE_EXTENSIONS },
            "download-progress" to { -201 },
            "download-error" to { -202 },
            "download-paused" to { -203 },
            "sync-questions" to { -901 },
            "sync-stopped" to { -902 },
            "sync-long-run" to { -903 },
            "sync-test-message" to { -905 },
            "source-migration-progress" to { 200_000_000 + (it.hashCode() and 0x07FFFFFF) },
            "source-migration-result" to { 500_000_000 + (it.hashCode() and 0x07FFFFFF) },
        )
    }
}
