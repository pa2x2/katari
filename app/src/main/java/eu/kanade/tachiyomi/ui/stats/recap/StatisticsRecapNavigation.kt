package eu.kanade.tachiyomi.ui.stats.recap

import android.content.Intent
import androidx.core.content.IntentCompat
import eu.kanade.tachiyomi.ui.stats.recap.period.StatisticsRecapPeriod

object StatisticsRecapNavigation {
    const val ACTION_OPEN_RECAP = "app.katari.action.OPEN_STATISTICS_RECAP"
    const val EXTRA_PERIOD = "statistics_recap_period"

    fun periodOf(intent: Intent): StatisticsRecapPeriod? =
        IntentCompat.getSerializableExtra(intent, EXTRA_PERIOD, StatisticsRecapPeriod::class.java)
}
