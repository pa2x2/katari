package eu.kanade.tachiyomi.ui.main.destination

import app.katari.sourcemigration.review.SourceMigrationReviewScreen
import app.katari.sync.ui.question.SyncQuestionsScreen
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationScreen
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import eu.kanade.tachiyomi.ui.entry.EntryScreen
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.update.report.LibraryUpdateReportScreen
import eu.kanade.tachiyomi.ui.main.link.openAppLink
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.stats.recap.StatisticsRecapScreen

/**
 * Opens [destination]'s screen in the home this navigator shows, which must already show the destination's profile.
 * The library opens over whatever shows, the others from the home's root.
 */
suspend fun Navigator.openHomeDestination(destination: HomeDestination) {
    if (destination !is HomeDestination.Library) popUntilRoot()
    when (destination) {
        is HomeDestination.Library -> HomeScreen.openTab(HomeScreen.Tab.Library())
        is HomeDestination.Updates -> HomeScreen.openTab(HomeScreen.Tab.Updates)
        is HomeDestination.LibraryUpdateReport -> push(LibraryUpdateReportScreen())
        is HomeDestination.LibraryUpdateSettings -> push(SettingsScreen(SettingsScreen.Destination.LibraryUpdates))
        is HomeDestination.StatisticsRecap -> push(StatisticsRecapScreen(destination.period))
        is HomeDestination.Entry -> push(EntryScreen(destination.entryId))
        HomeDestination.DownloadQueue -> push(DownloadQueueScreen())
        is HomeDestination.SourceMigrationReview -> push(SourceMigrationReviewScreen(destination.sessionId))
        HomeDestination.Extensions -> HomeScreen.openTab(HomeScreen.Tab.Browse(BrowseTab.Page.Extensions))
        is HomeDestination.Link -> openAppLink(destination.link)
        HomeDestination.SyncPage -> push(SettingsScreen(SettingsScreen.Destination.Sync))
        is HomeDestination.BackupDestination -> push(SettingsScreen(BackupDestinationScreen(destination.destinationId)))
        HomeDestination.SyncQuestions -> push(SyncQuestionsScreen())
    }
}
