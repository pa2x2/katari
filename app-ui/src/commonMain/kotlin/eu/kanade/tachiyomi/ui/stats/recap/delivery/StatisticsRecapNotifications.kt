package eu.kanade.tachiyomi.ui.stats.recap.delivery

import app.katari.core.common.platform.PlatformFacility

/**
 * Each platform's recap notifications: one for the month's recap and one for the year's, each shown in place of the
 * one before it, which opens the recap in its profile.
 */
@PlatformFacility
interface StatisticsRecapNotifications {
    fun post(recap: DueStatisticsRecap)

    fun withdrawYear()
}
