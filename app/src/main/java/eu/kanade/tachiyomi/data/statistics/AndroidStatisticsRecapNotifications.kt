package eu.kanade.tachiyomi.data.statistics

import android.app.Application
import androidx.core.app.NotificationCompat
import app.katari.notification.AppNotificationKind
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.ui.stats.recap.StatisticsRecapNavigation
import eu.kanade.tachiyomi.ui.stats.recap.delivery.DueStatisticsRecap
import eu.kanade.tachiyomi.ui.stats.recap.delivery.StatisticsRecapNotifications
import eu.kanade.tachiyomi.ui.stats.recap.delivery.notificationText
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.notify

@Inject
class AndroidStatisticsRecapNotifications(private val application: Application) : StatisticsRecapNotifications {
    override fun post(recap: DueStatisticsRecap) {
        when (recap) {
            is DueStatisticsRecap.Month ->
                notify(Notifications.ID_STATISTICS_RECAP, AppNotificationKind.MONTH_RECAP.id, recap)
            is DueStatisticsRecap.Year ->
                notify(Notifications.ID_STATISTICS_YEAR_RECAP, AppNotificationKind.YEAR_RECAP.id, recap)
        }
    }

    override fun withdrawYear() = application.cancelNotification(Notifications.ID_STATISTICS_YEAR_RECAP)

    private fun notify(id: Int, channelId: String, recap: DueStatisticsRecap) {
        val text = recap.notificationText(application)
        application.notify(id, channelId) {
            setSmallIcon(R.drawable.ic_katari)
            setContentTitle(text.title)
            setContentText(text.text)
            setStyle(NotificationCompat.BigTextStyle())
            setAutoCancel(true)
            setContentIntent(StatisticsRecapNavigation.pendingIntent(application, recap.profileId, recap.period, id))
        }
    }
}
