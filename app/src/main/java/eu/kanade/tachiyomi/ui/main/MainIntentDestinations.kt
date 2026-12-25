package eu.kanade.tachiyomi.ui.main

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import app.katari.android.sync.SyncNavigation
import app.katari.entry.interactions.source.EntrySourceNavigation
import app.katari.entry.viewer.settings.navigation.ViewerSettingsNavigation
import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import app.katari.sourcemigration.work.SourceMigrationNavigation
import app.katari.translation.api.host.TranslationSettingsNavigation
import eu.kanade.presentation.more.settings.screen.about.AboutNavigation
import eu.kanade.tachiyomi.data.backup.BackupNavigation
import eu.kanade.tachiyomi.ui.deeplink.isWebAddress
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
    Constants.SHORTCUT_MANGA ->
        intent.extras
            ?.takeIf { it.containsKey(Constants.ENTRY_EXTRA) }
            ?.getLong(Constants.ENTRY_EXTRA)
            ?.let { HomeDestination.Entry(profileId, it) }
    ACTION_OPEN_CHAPTER -> {
        val entryId = intent.getLongExtra(Constants.ENTRY_EXTRA, -1L)
        val chapterId = intent.getLongExtra(EXTRA_CHAPTER, -1L)
        HomeDestination.Chapter(profileId, entryId, intent.getLongExtra(EXTRA_OWNER_ENTRY, entryId), chapterId)
            .takeIf { entryId != -1L && chapterId != -1L }
    }
    Constants.SHORTCUT_UPDATES -> HomeDestination.Updates(profileId)
    Constants.SHORTCUT_HISTORY -> HomeDestination.History(profileId)
    Constants.SHORTCUT_SOURCES -> HomeDestination.Sources
    Constants.SHORTCUT_EXTENSIONS -> HomeDestination.Extensions
    Constants.SHORTCUT_DOWNLOADS -> HomeDestination.Queues
    ACTION_OPEN_CHAPTER_WORK_QUEUE ->
        intent.getStringExtra(EXTRA_CHAPTER_WORK_KIND)?.let { HomeDestination.ChapterWorkQueue(it, profileId) }
    Intent.ACTION_APPLICATION_PREFERENCES -> HomeDestination.Settings
    AboutNavigation.ACTION_OPEN_ABOUT -> HomeDestination.About
    LibraryUpdateReportNavigation.ACTION_OPEN_REPORT -> HomeDestination.LibraryUpdateReport(profileId)
    StatisticsRecapNavigation.ACTION_OPEN_RECAP ->
        StatisticsRecapNavigation.periodOf(intent)?.let { HomeDestination.StatisticsRecap(profileId, it) }
    EntrySourceNavigation.ACTION_OPEN_SOURCE_SETTINGS ->
        intent.getLongExtra(EntrySourceNavigation.EXTRA_SOURCE_ID, -1L)
            .takeIf { it != -1L }
            ?.let(HomeDestination::SourceSettings)
    EntrySourceNavigation.ACTION_OPEN_ENTRY ->
        intent.getLongExtra(Constants.ENTRY_EXTRA, -1L).takeIf { it != -1L }?.let(HomeDestination::ViewedEntry)
    EntrySourceNavigation.ACTION_OPEN_RELATED_ENTRY ->
        intent.getLongExtra(Constants.ENTRY_EXTRA, -1L).takeIf { it != -1L }?.let(HomeDestination::RelatedEntry)
    TranslationSettingsNavigation.ACTION_OPEN_SETTINGS -> HomeDestination.TranslationSettings
    BackupNavigation.ACTION_OPEN_DESTINATION ->
        intent.getStringExtra(BackupNavigation.EXTRA_DESTINATION)?.let(HomeDestination::BackupDestination)
    SyncNavigation.ACTION_OPEN_SYNC -> HomeDestination.SyncPage
    SyncNavigation.ACTION_OPEN_SYNC_QUESTIONS -> HomeDestination.SyncQuestions
    LibraryUpdateSettingsNavigation.ACTION_OPEN_SETTINGS -> HomeDestination.LibraryUpdateSettings(profileId)
    SourceMigrationNavigation.ACTION_OPEN_SESSION ->
        intent.getStringExtra(SourceMigrationNavigation.EXTRA_SESSION_ID)
            ?.takeIf(String::isNotBlank)
            ?.let { HomeDestination.SourceMigrationReview(SourceMigrationSessionId(it)) }
    ViewerSettingsNavigation.ACTION_OPEN_SETTINGS -> HomeDestination.ViewerSettings(
        surfaceId = intent.getStringExtra(ViewerSettingsNavigation.EXTRA_SURFACE_ID),
        highlight = intent.getStringExtra(ViewerSettingsNavigation.EXTRA_HIGHLIGHT),
    )
    // A shared address opens what it leads to; any other text is there to be translated
    Intent.ACTION_SEND ->
        intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf(String::isNotBlank)?.let { text ->
            if (isWebAddress(text)) HomeDestination.Search(text.trim()) else HomeDestination.Translator(text)
        }
    // Google Search and Assistant send their own action for "search *query* on Katari"
    Intent.ACTION_SEARCH, GOOGLE_SEARCH_ACTION ->
        intent.getStringExtra(SearchManager.QUERY)?.takeIf(String::isNotEmpty)?.let(HomeDestination::Search)
    MainActivity.INTENT_SEARCH -> intent.getStringExtra(MainActivity.INTENT_SEARCH_QUERY)
        ?.takeIf(String::isNotEmpty)
        ?.let { HomeDestination.GlobalSearch(it, intent.getStringExtra(MainActivity.INTENT_SEARCH_FILTER)) }
    Intent.ACTION_VIEW -> intent.data?.let { AppLink.of(AndroidUriLinkParts(it)) }?.let(HomeDestination::Link)
    else -> null
}

/**
 * The intent that has the main activity open [destination], as [homeDestinationOf] reads it back. Null for a link,
 * which keeps only what it opens, not its text.
 */
internal fun homeDestinationIntent(context: Context, destination: HomeDestination): Intent? {
    val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
    return when (destination) {
        is HomeDestination.Library -> intent.setAction(Constants.SHORTCUT_LIBRARY).inProfile(destination.profileId)
        is HomeDestination.Updates -> intent.setAction(Constants.SHORTCUT_UPDATES).inProfile(destination.profileId)
        is HomeDestination.History -> intent.setAction(Constants.SHORTCUT_HISTORY).inProfile(destination.profileId)
        is HomeDestination.LibraryUpdateReport ->
            intent.setAction(LibraryUpdateReportNavigation.ACTION_OPEN_REPORT).inProfile(destination.profileId)
        is HomeDestination.LibraryUpdateSettings ->
            intent.setAction(LibraryUpdateSettingsNavigation.ACTION_OPEN_SETTINGS).inProfile(destination.profileId)
        is HomeDestination.Entry -> intent.setAction(Constants.SHORTCUT_MANGA)
            .putExtra(Constants.ENTRY_EXTRA, destination.entryId)
            .inProfile(destination.profileId)
        is HomeDestination.Chapter -> intent.setAction(ACTION_OPEN_CHAPTER)
            .putExtra(Constants.ENTRY_EXTRA, destination.entryId)
            .putExtra(EXTRA_OWNER_ENTRY, destination.ownerEntryId)
            .putExtra(EXTRA_CHAPTER, destination.chapterId)
            .inProfile(destination.profileId)
        HomeDestination.Queues -> intent.setAction(Constants.SHORTCUT_DOWNLOADS)
        is HomeDestination.ChapterWorkQueue -> intent.setAction(ACTION_OPEN_CHAPTER_WORK_QUEUE)
            .putExtra(EXTRA_CHAPTER_WORK_KIND, destination.kindId)
            .let { intent -> destination.profileId?.let(intent::inProfile) ?: intent }
        is HomeDestination.StatisticsRecap -> intent.setAction(StatisticsRecapNavigation.ACTION_OPEN_RECAP)
            .putExtra(StatisticsRecapNavigation.EXTRA_PERIOD, destination.period)
            .inProfile(destination.profileId)
        is HomeDestination.SourceMigrationReview ->
            intent.setAction(SourceMigrationNavigation.ACTION_OPEN_SESSION)
                .putExtra(SourceMigrationNavigation.EXTRA_SESSION_ID, destination.sessionId.value)
        HomeDestination.SyncPage -> intent.setAction(SyncNavigation.ACTION_OPEN_SYNC)
        HomeDestination.SyncQuestions -> intent.setAction(SyncNavigation.ACTION_OPEN_SYNC_QUESTIONS)
        is HomeDestination.BackupDestination -> intent.setAction(BackupNavigation.ACTION_OPEN_DESTINATION)
            .putExtra(BackupNavigation.EXTRA_DESTINATION, destination.destinationId)
        HomeDestination.Extensions -> intent.setAction(Constants.SHORTCUT_EXTENSIONS)
        HomeDestination.Sources -> intent.setAction(Constants.SHORTCUT_SOURCES)
        HomeDestination.Settings -> intent.setAction(Intent.ACTION_APPLICATION_PREFERENCES)
        HomeDestination.About -> intent.setAction(AboutNavigation.ACTION_OPEN_ABOUT)
        is HomeDestination.SourceSettings -> intent.setAction(EntrySourceNavigation.ACTION_OPEN_SOURCE_SETTINGS)
            .putExtra(EntrySourceNavigation.EXTRA_SOURCE_ID, destination.sourceId)
        is HomeDestination.ViewedEntry -> intent.setAction(EntrySourceNavigation.ACTION_OPEN_ENTRY)
            .putExtra(Constants.ENTRY_EXTRA, destination.entryId)
        is HomeDestination.RelatedEntry -> intent.setAction(EntrySourceNavigation.ACTION_OPEN_RELATED_ENTRY)
            .putExtra(Constants.ENTRY_EXTRA, destination.entryId)
        HomeDestination.TranslationSettings -> intent.setAction(TranslationSettingsNavigation.ACTION_OPEN_SETTINGS)
        is HomeDestination.ViewerSettings -> intent.setAction(ViewerSettingsNavigation.ACTION_OPEN_SETTINGS)
            .putExtra(ViewerSettingsNavigation.EXTRA_SURFACE_ID, destination.surfaceId)
            .putExtra(ViewerSettingsNavigation.EXTRA_HIGHLIGHT, destination.highlight)
        is HomeDestination.Translator -> intent.setAction(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, destination.text)
        is HomeDestination.Search -> intent.setAction(
            Intent.ACTION_SEARCH,
        ).putExtra(SearchManager.QUERY, destination.query)
        is HomeDestination.GlobalSearch -> intent.setAction(MainActivity.INTENT_SEARCH)
            .putExtra(MainActivity.INTENT_SEARCH_QUERY, destination.query)
            .putExtra(MainActivity.INTENT_SEARCH_FILTER, destination.extensionFilter)
        is HomeDestination.Link -> null
    }
}

private fun Intent.inProfile(profileId: Long): Intent = putExtra(Constants.PROFILE_EXTRA, profileId)

private const val ACTION_OPEN_CHAPTER = "eu.kanade.tachiyomi.OPEN_CHAPTER"
private const val EXTRA_OWNER_ENTRY = "owner_entry"
private const val EXTRA_CHAPTER = "chapter"
private const val ACTION_OPEN_CHAPTER_WORK_QUEUE = "eu.kanade.tachiyomi.OPEN_CHAPTER_WORK_QUEUE"
private const val EXTRA_CHAPTER_WORK_KIND = "chapter_work_kind"

internal const val GOOGLE_SEARCH_ACTION = "com.google.android.gms.actions.SEARCH_ACTION"
