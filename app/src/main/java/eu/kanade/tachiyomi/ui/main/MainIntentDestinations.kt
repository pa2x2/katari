package eu.kanade.tachiyomi.ui.main

import android.app.SearchManager
import android.content.Intent
import app.katari.android.sync.SyncNavigation
import app.katari.entry.interactions.source.EntrySourceNavigation
import app.katari.entry.viewer.settings.navigation.ViewerSettingsNavigation
import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import app.katari.sourcemigration.work.SourceMigrationNotifier
import app.katari.translation.api.host.TranslationSettingsNavigation
import eu.kanade.tachiyomi.data.backup.BackupNavigation
import eu.kanade.tachiyomi.ui.library.update.LibraryUpdateSettingsNavigation
import eu.kanade.tachiyomi.ui.library.update.report.LibraryUpdateReportNavigation
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import eu.kanade.tachiyomi.ui.main.link.AppLink
import eu.kanade.tachiyomi.ui.stats.recap.StatisticsRecapNavigation
import tachiyomi.core.common.Constants

/**
 * The home destination [intent] asks the main activity to open, read once the intent's profile, [profileId], is open:
 * the launcher's shortcuts, the system's app settings entry, notifications, other apps' text and searches, and viewed
 * links. Null for an intent the main activity doesn't open, or one missing what its destination needs.
 */
internal fun homeDestinationOf(intent: Intent, profileId: Long): HomeDestination? = when (intent.action) {
    Constants.SHORTCUT_LIBRARY -> HomeDestination.Library(profileId)
    Constants.SHORTCUT_MANGA,
    Constants.SHORTCUT_ANIME,
    -> intent.extras
        ?.takeIf { it.containsKey(Constants.ENTRY_EXTRA) }
        ?.getLong(Constants.ENTRY_EXTRA)
        ?.let { HomeDestination.Entry(profileId, it) }
    Constants.SHORTCUT_UPDATES -> HomeDestination.Updates(profileId)
    Constants.SHORTCUT_HISTORY -> HomeDestination.History(profileId)
    Constants.SHORTCUT_SOURCES -> HomeDestination.Sources
    Constants.SHORTCUT_EXTENSIONS -> HomeDestination.Extensions
    Constants.SHORTCUT_DOWNLOADS -> HomeDestination.DownloadQueue
    Intent.ACTION_APPLICATION_PREFERENCES -> HomeDestination.Settings
    LibraryUpdateReportNavigation.ACTION_OPEN_REPORT -> HomeDestination.LibraryUpdateReport(profileId)
    StatisticsRecapNavigation.ACTION_OPEN_RECAP ->
        StatisticsRecapNavigation.periodOf(intent)?.let { HomeDestination.StatisticsRecap(profileId, it) }
    EntrySourceNavigation.ACTION_OPEN_SOURCE_SETTINGS ->
        intent.getLongExtra(EntrySourceNavigation.EXTRA_SOURCE_ID, -1L)
            .takeIf { it != -1L }
            ?.let(HomeDestination::SourceSettings)
    TranslationSettingsNavigation.ACTION_OPEN_SETTINGS -> HomeDestination.TranslationSettings
    BackupNavigation.ACTION_OPEN_DESTINATION ->
        intent.getStringExtra(BackupNavigation.EXTRA_DESTINATION)?.let(HomeDestination::BackupDestination)
    SyncNavigation.ACTION_OPEN_SYNC -> HomeDestination.SyncPage
    SyncNavigation.ACTION_OPEN_SYNC_QUESTIONS -> HomeDestination.SyncQuestions
    LibraryUpdateSettingsNavigation.ACTION_OPEN_SETTINGS -> HomeDestination.LibraryUpdateSettings(profileId)
    SourceMigrationNotifier.ACTION_OPEN_SOURCE_MIGRATION_SESSION ->
        intent.getStringExtra(SourceMigrationNotifier.EXTRA_SOURCE_MIGRATION_SESSION_ID)
            ?.takeIf(String::isNotBlank)
            ?.let { HomeDestination.SourceMigrationReview(SourceMigrationSessionId(it)) }
    ViewerSettingsNavigation.ACTION_OPEN_SETTINGS -> HomeDestination.ViewerSettings(
        surfaceId = intent.getStringExtra(ViewerSettingsNavigation.EXTRA_SURFACE_ID),
        highlight = intent.getStringExtra(ViewerSettingsNavigation.EXTRA_HIGHLIGHT),
    )
    Intent.ACTION_SEND ->
        intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf(String::isNotBlank)?.let(HomeDestination::Translator)
    // Google Search and Assistant send their own action for "search *query* on Katari"
    Intent.ACTION_SEARCH, GOOGLE_SEARCH_ACTION ->
        intent.getStringExtra(SearchManager.QUERY)?.takeIf(String::isNotEmpty)?.let(HomeDestination::Search)
    MainActivity.INTENT_SEARCH -> intent.getStringExtra(MainActivity.INTENT_SEARCH_QUERY)
        ?.takeIf(String::isNotEmpty)
        ?.let { HomeDestination.GlobalSearch(it, intent.getStringExtra(MainActivity.INTENT_SEARCH_FILTER)) }
    Intent.ACTION_VIEW -> intent.data?.let { AppLink.of(AndroidUriLinkParts(it)) }?.let(HomeDestination::Link)
    else -> null
}

internal const val GOOGLE_SEARCH_ACTION = "com.google.android.gms.actions.SEARCH_ACTION"
