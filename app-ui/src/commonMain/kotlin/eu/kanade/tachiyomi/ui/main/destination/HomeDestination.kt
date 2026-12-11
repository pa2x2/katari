package eu.kanade.tachiyomi.ui.main.destination

import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import eu.kanade.tachiyomi.ui.main.link.AppLink
import eu.kanade.tachiyomi.ui.stats.recap.period.StatisticsRecapPeriod

/**
 * A place in the app's home that something outside it opens, such as a notification, a launch or a link handed to the
 * app. Those of a profile open in it, switching to it first. [openHomeDestination] opens one.
 */
sealed interface HomeDestination {
    data class Library(val profileId: Long) : HomeDestination

    data class Updates(val profileId: Long) : HomeDestination

    data class History(val profileId: Long) : HomeDestination

    data class LibraryUpdateReport(val profileId: Long) : HomeDestination

    data class LibraryUpdateSettings(val profileId: Long) : HomeDestination

    data class Entry(val profileId: Long, val entryId: Long) : HomeDestination

    /**
     * A chapter or episode in its reader or player, over the page of [entryId], the entry the library shows; for a
     * merged entry, [ownerEntryId] is the title the chapter comes from. [HomeChapterOpener] opens the chapter.
     */
    data class Chapter(
        val profileId: Long,
        val entryId: Long,
        val ownerEntryId: Long,
        val chapterId: Long,
    ) : HomeDestination

    /** The download queue, in whichever profile the home shows: it lists every profile's downloads. */
    data object DownloadQueue : HomeDestination

    data class StatisticsRecap(val profileId: Long, val period: StatisticsRecapPeriod) : HomeDestination

    /** The review of a migration session, in the session's profile, while the session hasn't ended. */
    data class SourceMigrationReview(val sessionId: SourceMigrationSessionId) : HomeDestination

    /** The Sync page, in whichever profile the home shows: sync is the device's, for every profile. */
    data object SyncPage : HomeDestination

    /** The sync questions waiting for an answer, in whichever profile the home shows. */
    data object SyncQuestions : HomeDestination

    /** A backup destination's page, in whichever profile the home shows: backups are the device's. */
    data class BackupDestination(val destinationId: String) : HomeDestination

    /** The extensions page, in whichever profile the home shows: extensions are installed for every profile. */
    data object Extensions : HomeDestination

    /** The sources page, in whichever profile the home shows. */
    data object Sources : HomeDestination

    /** The settings' first page, in whichever profile the home shows. */
    data object Settings : HomeDestination

    /** A source's own settings, in whichever profile the home shows. */
    data class SourceSettings(val sourceId: Long) : HomeDestination

    /** The translation settings, in whichever profile the home shows. */
    data object TranslationSettings : HomeDestination

    /**
     * The readers' settings, in whichever profile the home shows, at the viewer [surfaceId] names when it does, with
     * the row titled [highlight] pulsing when it does.
     */
    data class ViewerSettings(val surfaceId: String?, val highlight: String?) : HomeDestination

    /** The translator with [text] to translate, in whichever profile the home shows. */
    data class Translator(val text: String) : HomeDestination

    /**
     * What a search handed to the app finds, in whichever profile the home shows: the entry or chapter that [query]
     * names, or else a search of every source for it.
     */
    data class Search(val query: String) : HomeDestination

    /**
     * A search of every source for [query], in whichever profile the home shows, among the sources of the extension
     * [extensionFilter] names when it does.
     */
    data class GlobalSearch(val query: String, val extensionFilter: String?) : HomeDestination

    /**
     * What a link handed to the app opens, such as a launch's, in whichever profile the home shows: as on Android,
     * links carry no profile.
     */
    data class Link(val link: AppLink) : HomeDestination
}
