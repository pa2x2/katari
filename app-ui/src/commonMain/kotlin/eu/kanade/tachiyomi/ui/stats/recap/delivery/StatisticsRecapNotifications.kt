package eu.kanade.tachiyomi.ui.stats.recap.delivery

import app.katari.core.platform.PlatformContext
import app.katari.notification.AppNotificationKind
import app.katari.platform.presentation.platformPresentation
import app.katari.ui.notification.AppNotification
import app.katari.ui.notification.NotificationKey
import app.katari.ui.notification.NotificationPoster
import app.katari.ui.notification.NotificationResponse
import dev.zacsweers.metro.Inject
import eu.kanade.presentation.more.stats.components.statisticsDurationFormatter
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import tachiyomi.i18n.MR
import tachiyomi.i18n.locale.formatLocale
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.statistics_active_day_count
import tachiyomi.i18n.statistics_recap_notification_title
import tachiyomi.i18n.statistics_recap_year_so_far
import tachiyomi.i18n.statistics_year_recap_notification_title
import java.time.format.TextStyle

/**
 * The recap notifications: one for the month's recap and one for the year's, each shown in place of the one before it,
 * which opens the recap in its profile.
 */
@Inject
class StatisticsRecapNotifications(private val context: PlatformContext, private val poster: NotificationPoster) {
    fun post(recap: DueStatisticsRecap) {
        val duration = context.statisticsDurationFormatter()(recap.headline.durationMillis)
        val onClick = NotificationResponse.Open(HomeDestination.StatisticsRecap(recap.profileId, recap.period))
        when (recap) {
            is DueStatisticsRecap.Month -> {
                val monthName = recap.period.month.month.getDisplayName(TextStyle.FULL_STANDALONE, formatLocale())
                val activeDays = context.pluralStringResource(
                    MR.plurals.statistics_active_day_count,
                    recap.headline.activeDays,
                    recap.headline.activeDays,
                )
                poster.post(
                    MONTH_RECAP,
                    AppNotification(
                        kind = AppNotificationKind.MONTH_RECAP,
                        title = context.stringResource(
                            MR.strings.statistics_recap_notification_title,
                            monthName,
                            duration,
                        ),
                        body = context.stringResource(platformPresentation.pointer.recapNotificationText, activeDays),
                        onClick = onClick,
                    ),
                )
            }
            is DueStatisticsRecap.Year -> {
                val label = if (recap.period.isSoFar) {
                    context.stringResource(MR.strings.statistics_recap_year_so_far, recap.period.year.toString())
                } else {
                    recap.period.year.toString()
                }
                poster.post(
                    YEAR_RECAP,
                    AppNotification(
                        kind = AppNotificationKind.YEAR_RECAP,
                        title = context.stringResource(MR.strings.statistics_year_recap_notification_title, label),
                        body = context.stringResource(platformPresentation.pointer.yearRecapNotificationText, duration),
                        onClick = onClick,
                    ),
                )
            }
        }
    }

    fun withdrawYear() = poster.withdraw(YEAR_RECAP)

    private companion object {
        val MONTH_RECAP = NotificationKey("statistics-month-recap")
        val YEAR_RECAP = NotificationKey("statistics-year-recap")
    }
}
