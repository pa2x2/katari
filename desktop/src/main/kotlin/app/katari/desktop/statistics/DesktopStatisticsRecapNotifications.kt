package app.katari.desktop.statistics

import app.katari.core.platform.PlatformContext
import app.katari.notification.AppNotificationKind
import app.katari.ui.notification.AppNotification
import app.katari.ui.notification.NotificationKey
import app.katari.ui.notification.NotificationPoster
import app.katari.ui.notification.NotificationResponse
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import eu.kanade.tachiyomi.ui.stats.recap.delivery.DueStatisticsRecap
import eu.kanade.tachiyomi.ui.stats.recap.delivery.StatisticsRecapNotifications
import eu.kanade.tachiyomi.ui.stats.recap.delivery.notificationText

@Inject
class DesktopStatisticsRecapNotifications(
    private val context: PlatformContext,
    private val notifications: NotificationPoster,
) : StatisticsRecapNotifications {
    override fun post(recap: DueStatisticsRecap) {
        val text = recap.notificationText(context)
        val (key, kind) = when (recap) {
            is DueStatisticsRecap.Month -> MONTH_RECAP to AppNotificationKind.MONTH_RECAP
            is DueStatisticsRecap.Year -> YEAR_RECAP to AppNotificationKind.YEAR_RECAP
        }
        notifications.post(
            key,
            AppNotification(
                kind = kind,
                title = text.title,
                body = text.text,
                onClick = NotificationResponse.Open(HomeDestination.StatisticsRecap(recap.profileId, recap.period)),
            ),
        )
    }

    override fun withdrawYear() = notifications.withdraw(YEAR_RECAP)

    private companion object {
        val MONTH_RECAP = NotificationKey("statistics-month-recap")
        val YEAR_RECAP = NotificationKey("statistics-year-recap")
    }
}
