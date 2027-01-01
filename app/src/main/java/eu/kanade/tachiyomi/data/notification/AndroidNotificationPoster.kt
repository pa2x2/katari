package eu.kanade.tachiyomi.data.notification

import android.app.Application
import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.service.notification.StatusBarNotification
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
import coil3.Image
import coil3.toBitmap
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

    // What was posted in place of a notification a service goes to the foreground with, by id, until settle()
    private val postedMeanwhile = HashMap<Int, Notification?>()

    override val showsImages = true

    override fun post(key: NotificationKey, notification: AppNotification) {
        val id = idOf(key)
        val built = build(id, notification)
        synchronized(postedMeanwhile) {
            if (id in postedMeanwhile) postedMeanwhile[id] = built
            application.notify(id, built)
        }
    }

    override fun postGroup(
        key: NotificationKey,
        summary: AppNotification,
        members: Map<NotificationKey, AppNotification>,
    ) {
        val summaryId = idOf(key)
        val group = "$ID.group.${key.systemName}"
        application.notify(summaryId, build(summaryId, summary, group, isSummary = true))
        application.notify(
            members.map { (memberKey, member) ->
                val id = idOf(memberKey)
                NotificationManagerCompat.NotificationWithIdAndTag(id, build(id, member, group, isSummary = false))
            },
        )
    }

    override fun withdraw(key: NotificationKey) = withdraw(idOf(key))

    /** What has work of [serviceType] run in the foreground, showing [notification] under [key] while it runs. */
    fun foreground(key: NotificationKey, notification: AppNotification, serviceType: Int): ForegroundInfo {
        val id = idOf(key)
        synchronized(postedMeanwhile) { postedMeanwhile[id] = null }
        return ForegroundInfo(id, build(id, notification), serviceType)
    }

    /** Shows again what was posted under [info]'s key since [foreground] made it, over which the service posts it. */
    fun settle(info: ForegroundInfo) {
        synchronized(postedMeanwhile) {
            postedMeanwhile.remove(info.notificationId)?.let { application.notify(info.notificationId, it) }
        }
    }

    private fun build(
        id: Int,
        notification: AppNotification,
        group: String? = null,
        isSummary: Boolean = false,
    ): Notification {
        forget(id)
        notification.onClick?.let { answers[requestCode(id, CLICK)] = it }
        notification.actions.forEachIndexed { index, action -> answers[requestCode(id, index)] = action.response }
        val answered = Answered(id, notification.isOngoing)
        return application.notificationBuilder(notification.kind.id) {
            setSmallIcon(iconOf(notification.kind))
            setContentTitle(notification.title)
            notification.body?.let {
                setContentText(it)
                setStyle(NotificationCompat.BigTextStyle().bigText(it))
            }
            setSubText(notification.subtitle)
            notification.image?.let { setLargeIcon(it.toCircle()) }
            notification.publicBody?.let {
                setPublicVersion(
                    application.notificationBuilder(notification.kind.id) {
                        setSmallIcon(iconOf(notification.kind))
                        setContentTitle(notification.title)
                        setContentText(it)
                        setSubText(notification.subtitle)
                    }.build(),
                )
            }
            group?.let {
                setGroup(it)
                setGroupSummary(isSummary)
                // Only the summary alerts, once for the whole group
                setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
            }
            notification.progress?.let { setProgress(it.total, it.done, it.total == 0) }
            setOngoing(notification.isOngoing)
            setOnlyAlertOnce(notification.isOngoing)
            setAutoCancel(!notification.isOngoing)
            notification.timeout?.let { setTimeoutAfter(it.inWholeMilliseconds) }
            notification.onClick?.let { setContentIntent(pendingIntentOf(it, requestCode(id, CLICK), answered)) }
            notification.actions.forEachIndexed { index, action ->
                pendingIntentOf(action.response, requestCode(id, index), answered)
                    ?.let { addAction(0, action.label, it) }
            }
        }.build()
    }

    /** Runs the answer that [intent], of a notification this poster posted, asks for. */
    fun answer(intent: Intent) {
        when (val response = answers[intent.getIntExtra(EXTRA_REQUEST_CODE, 0)]) {
            is NotificationResponse.Run -> scope.launch { response.action() }
            is NotificationResponse.Show -> scope.launch(Dispatchers.Main) { response.action() }
            is NotificationResponse.Open,
            is NotificationResponse.Apply,
            is NotificationResponse.OpenLink,
            is NotificationResponse.OpenFile,
            is NotificationResponse.Share,
            null,
            -> Unit
        }
    }

    /**
     * Opening something in the app or carrying out a command takes away the notification [answered] is about, unless
     * it shows work under way: Android takes it away by itself only on a click.
     */
    private fun pendingIntentOf(response: NotificationResponse, requestCode: Int, answered: Answered): PendingIntent? {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return when (response) {
            is NotificationResponse.Open -> homeDestinationIntent(application, response.destination)
                ?.answering(answered)
                ?.let { PendingIntent.getActivity(application, requestCode, it, flags) }
            is NotificationResponse.Apply -> PendingIntent.getBroadcast(
                application,
                requestCode,
                NotificationReceiver.commandIntent(application, response.command).answering(answered),
                flags,
            )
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

    // Pictures show in a circle, as Android shows people's
    private fun Image.toCircle(): Bitmap {
        // Software drawing can't read a hardware bitmap
        val picture = toBitmap().let {
            if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it
        }
        val size = minOf(picture.width, picture.height)
        val shader = BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setTranslate((size - picture.width) / 2f, (size - picture.height) / 2f) })
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            .also { Canvas(it).drawCircle(size / 2f, size / 2f, size / 2f, paint) }
    }

    private fun Intent.answering(answered: Answered): Intent {
        if (answered.isOngoing) return this
        return putExtra(EXTRA_NOTIFICATION_ID, answered.id)
    }

    /** Takes away the notification [intent] answered. */
    fun withdrawAnswered(intent: Intent) {
        if (intent.hasExtra(EXTRA_NOTIFICATION_ID)) withdraw(intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0))
    }

    /** With the last of a group goes its summary, as the system does only when the user takes the last one away. */
    private fun withdraw(id: Int) {
        val manager = NotificationManagerCompat.from(application)
        val shown = manager.activeNotifications
        val groupKey = shown.find { it.id == id && !it.isSummary }?.groupKey
        val rest = shown.filter { groupKey != null && it.groupKey == groupKey && it.id != id }
        val summary = rest.singleOrNull()?.takeIf { it.isSummary }
        listOfNotNull(id, summary?.id).forEach {
            forget(it)
            synchronized(postedMeanwhile) {
                if (it in postedMeanwhile) postedMeanwhile[it] = null
                manager.cancel(it)
            }
        }
    }

    private val StatusBarNotification.isSummary: Boolean
        get() = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0

    private fun forget(id: Int) {
        (listOf(CLICK) + (0 until MAX_ACTIONS)).forEach { answers.remove(requestCode(id, it)) }
    }

    private fun requestCode(id: Int, answer: Int) = 31 * id + answer

    private fun idOf(key: NotificationKey): Int = key.systemName.hashCode()

    private val NotificationKey.systemName: String
        get() = tag?.let { "$name-$it" } ?: name

    /** The notification an answer comes from. */
    private class Answered(val id: Int, val isOngoing: Boolean)

    private fun iconOf(kind: NotificationKind): Int = when (kind) {
        is LibraryUpdatesNotificationKind -> R.drawable.ic_katari
        is AppNotificationKind -> when (kind) {
            AppNotificationKind.LIBRARY_PROGRESS,
            AppNotificationKind.SOURCE_MIGRATION_PROGRESS,
            AppNotificationKind.SOURCE_MIGRATION_COMPLETE,
            -> MaterialSymbolsR.drawable.rounded_refresh
            AppNotificationKind.LIBRARY_ERRORS -> MaterialSymbolsR.drawable.rounded_filled_warning
            AppNotificationKind.DOWNLOAD_PROGRESS,
            AppNotificationKind.DOWNLOAD_PROCESSING,
            -> android.R.drawable.stat_sys_download
            AppNotificationKind.DOWNLOAD_ERRORS -> android.R.drawable.stat_sys_warning
            AppNotificationKind.EXTENSION_UPDATES -> MaterialSymbolsR.drawable.rounded_filled_extension
            AppNotificationKind.VIDEO_PLAYBACK -> MaterialSymbolsR.drawable.rounded_filled_play_arrow
            AppNotificationKind.INCOGNITO_MODE -> MaterialSymbolsR.drawable.rounded_eyeglasses_2
            AppNotificationKind.COMMON,
            AppNotificationKind.APP_UPDATES,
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

        private const val EXTRA_NOTIFICATION_ID = "$ID.notification.NOTIFICATION_ID"

        private const val CLICK = -1

        // More than Android shows on a notification
        private const val MAX_ACTIONS = 4
    }
}
