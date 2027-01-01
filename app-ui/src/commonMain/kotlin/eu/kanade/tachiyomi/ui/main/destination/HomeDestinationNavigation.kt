package eu.kanade.tachiyomi.ui.main.destination

import app.katari.sourcemigration.review.SourceMigrationReviewScreen
import app.katari.sync.ui.question.SyncQuestionsScreen
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.more.settings.screen.data.destination.BackupDestinationScreen
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.deeplink.DeepLinkScreen
import eu.kanade.tachiyomi.ui.deeplink.searchScreen
import eu.kanade.tachiyomi.ui.entry.EntryScreen
import eu.kanade.tachiyomi.ui.entry.open.SingleTitleOpeningScreen
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.update.report.LibraryUpdateReportScreen
import eu.kanade.tachiyomi.ui.main.link.openAppLink
import eu.kanade.tachiyomi.ui.queues.QueuesScreen
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.stats.recap.StatisticsRecapScreen
import eu.kanade.tachiyomi.ui.translator.TranslatorScreen

/**
 * Opens [destination]'s screen in the home this navigator shows, which must already show the destination's profile.
 * A viewer's title and one related to it, the settings' first page, a source's settings, the translation and readers'
 * settings and the translator open over whatever shows; the others open from the home's root.
 */
fun Navigator.openHomeDestination(destination: HomeDestination) {
    when (destination) {
        is HomeDestination.Library -> fromRoot { HomeScreen.openTab(HomeScreen.Tab.Library) }
        is HomeDestination.Updates -> fromRoot { HomeScreen.openTab(HomeScreen.Tab.Updates) }
        is HomeDestination.History -> fromRoot { HomeScreen.openTab(HomeScreen.Tab.History) }
        is HomeDestination.LibraryUpdateReport -> fromRoot { push(LibraryUpdateReportScreen()) }
        is HomeDestination.LibraryUpdateSettings ->
            fromRoot { push(SettingsScreen(SettingsScreen.Destination.LibraryUpdates)) }
        is HomeDestination.StatisticsRecap -> fromRoot { push(StatisticsRecapScreen(destination.period)) }
        is HomeDestination.Entry -> fromRoot { push(EntryScreen(destination.entryId)) }
        is HomeDestination.ViewedEntry -> showViewedEntry(destination.entryId)
        is HomeDestination.RelatedEntry -> showRelatedEntry(destination.entryId)
        // The page the viewer leaves for, which the platform opens over it
        is HomeDestination.Chapter -> fromRoot { push(EntryScreen(destination.entryId)) }
        HomeDestination.Queues -> fromRoot { push(QueuesScreen()) }
        is HomeDestination.ChapterWorkQueue -> fromRoot { push(QueuesScreen(destination.kindId)) }
        is HomeDestination.SourceMigrationReview -> fromRoot {
            push(SourceMigrationReviewScreen(destination.sessionId))
        }
        HomeDestination.Extensions -> openBrowse(BrowseTab.Page.Extensions)
        HomeDestination.Sources -> openBrowse(BrowseTab.Page.Sources)
        is HomeDestination.Link -> openAppLink(destination.link)
        HomeDestination.SyncPage -> fromRoot { push(SettingsScreen(SettingsScreen.Destination.Sync)) }
        is HomeDestination.BackupDestination ->
            fromRoot { push(SettingsScreen(BackupDestinationScreen(destination.destinationId))) }
        HomeDestination.SyncQuestions -> fromRoot { push(SyncQuestionsScreen()) }
        HomeDestination.Settings -> push(SettingsScreen())
        HomeDestination.About -> fromRoot { push(SettingsScreen(SettingsScreen.Destination.About)) }
        HomeDestination.TranslationSettings -> push(SettingsScreen(SettingsScreen.Destination.Translation))
        is HomeDestination.ViewerSettings -> push(
            SettingsScreen(SettingsScreen.Destination.Readers, destination.surfaceId, destination.highlight),
        )
        is HomeDestination.Translator -> push(TranslatorScreen(destination.text))
        is HomeDestination.Search -> fromRoot { push(DeepLinkScreen(destination.query)) }
        is HomeDestination.GlobalSearch ->
            fromRoot { push(searchScreen(destination.query, destination.extensionFilter)) }
    }
}

fun Navigator.openBrowse(page: BrowseTab.Page) = fromRoot { HomeScreen.openTab(HomeScreen.Tab.Browse(page)) }

/** Shows what [query] finds in the library. */
suspend fun Navigator.searchLibrary(query: String) = fromRoot { HomeScreen.searchLibrary(query) }

/** Shows the details page of the title a viewer over this navigator's screens left, unless it opened from that page. */
fun Navigator.showViewedEntry(entryId: Long) {
    if ((lastItem as? EntryScreen)?.entryId != entryId) push(EntryScreen(entryId))
}

/** Opens a title picked at the end of the one a viewer over this navigator's screens showed: its content or details. */
fun Navigator.showRelatedEntry(entryId: Long) {
    push(SingleTitleOpeningScreen(entryId, fromSource = true))
}

private inline fun Navigator.fromRoot(open: Navigator.() -> Unit) {
    // The home is in the outermost navigator; a page opened from Settings has one of its own
    val home = generateSequence(this) { it.parent }.last()
    home.popUntilRoot()
    home.open()
}
