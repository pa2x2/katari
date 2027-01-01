package eu.kanade.tachiyomi.ui.home.navigation

import app.katari.starrequest.StarRequest
import eu.kanade.tachiyomi.extension.PendingExtensionUpdates
import eu.kanade.tachiyomi.ui.stats.recap.delivery.StatisticsUnopenedYearRecap

/** Graph entry points of the home tabs' badges and of what Pon asks beside them. */
interface HomeNavigationGraph {
    val pendingExtensionUpdates: PendingExtensionUpdates
    val statisticsUnopenedYearRecap: StatisticsUnopenedYearRecap
    val starRequest: StarRequest
}
