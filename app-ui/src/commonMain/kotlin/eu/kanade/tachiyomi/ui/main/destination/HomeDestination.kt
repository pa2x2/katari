package eu.kanade.tachiyomi.ui.main.destination

import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import eu.kanade.tachiyomi.ui.main.link.AppLink
import eu.kanade.tachiyomi.ui.stats.recap.period.StatisticsRecapPeriod
import kotlinx.serialization.Serializable

/**
 * A place in the app's home that something outside it opens, such as a notification, a launch or a link handed to the
 * app. Those of a profile open in it, switching to it first. [openHomeDestination] opens one.
 */
@Serializable
sealed interface HomeDestination {
    @Serializable
    data class Library(val profileId: Long) : HomeDestination

    @Serializable
    data class Updates(val profileId: Long) : HomeDestination

    @Serializable
    data class History(val profileId: Long) : HomeDestination

    @Serializable
    data class LibraryUpdateReport(val profileId: Long) : HomeDestination

    @Serializable
    data class LibraryUpdateSettings(val profileId: Long) : HomeDestination

    @Serializable
    data class Entry(val profileId: Long, val entryId: Long) : HomeDestination

    /** The details page a viewer leaves for, of the title it shows, over the screen the viewer was opened from. */
    @Serializable
    data class ViewedEntry(val entryId: Long) : HomeDestination

    /** A title picked at the end of the one a viewer showed, opened as a tap in a list opens it. */
    @Serializable
    data class RelatedEntry(val entryId: Long) : HomeDestination

    /**
     * A chapter or episode in its reader or player, over the page of [entryId], the entry the library shows; for a
     * merged entry, [ownerEntryId] is the title the chapter comes from. [HomeChapterOpener] opens the chapter.
     */
    @Serializable
    data class Chapter(
        val profileId: Long,
        val entryId: Long,
        val ownerEntryId: Long,
        val chapterId: Long,
    ) : HomeDestination

    /** The queues, on the downloads, in whichever profile the home shows: these cover every profile. */
    @Serializable
    data object Queues : HomeDestination

    /**
     * The queues, on the background work whose kind has the id [kindId]. Each profile has its own; a null [profileId]
     * is whichever profile the home shows.
     */
    @Serializable
    data class ChapterWorkQueue(val kindId: String, val profileId: Long?) : HomeDestination

    @Serializable
    data class StatisticsRecap(val profileId: Long, val period: StatisticsRecapPeriod) : HomeDestination

    /** The review of a migration session, in the session's profile, while the session hasn't ended. */
    @Serializable
    data class SourceMigrationReview(val sessionId: SourceMigrationSessionId) : HomeDestination

    /** The Sync page, in whichever profile the home shows: sync is the device's, for every profile. */
    @Serializable
    data object SyncPage : HomeDestination

    /** The sync questions waiting for an answer, in whichever profile the home shows. */
    @Serializable
    data object SyncQuestions : HomeDestination

    /** A backup destination's page, in whichever profile the home shows: backups are the device's. */
    @Serializable
    data class BackupDestination(val destinationId: String) : HomeDestination

    /** The extensions page, in whichever profile the home shows: extensions are installed for every profile. */
    @Serializable
    data object Extensions : HomeDestination

    /** The sources page, in whichever profile the home shows. */
    @Serializable
    data object Sources : HomeDestination

    /** The settings' first page, in whichever profile the home shows. */
    @Serializable
    data object Settings : HomeDestination

    /** The About page, in whichever profile the home shows. */
    @Serializable
    data object About : HomeDestination

    /** A source's own settings, in whichever profile the home shows. */
    @Serializable
    data class SourceSettings(val sourceId: Long) : HomeDestination

    /** The translation settings, in whichever profile the home shows. */
    @Serializable
    data object TranslationSettings : HomeDestination

    /**
     * The readers' settings, in whichever profile the home shows, at the viewer [surfaceId] names when it does, with
     * the row titled [highlight] pulsing when it does.
     */
    @Serializable
    data class ViewerSettings(val surfaceId: String?, val highlight: String?) : HomeDestination

    /** The translator with [text] to translate, in whichever profile the home shows. */
    @Serializable
    data class Translator(val text: String) : HomeDestination

    /**
     * What a search handed to the app finds, in whichever profile the home shows: the entry or chapter that [query]
     * names, or else a search of every source for it.
     */
    @Serializable
    data class Search(val query: String) : HomeDestination

    /**
     * A search of every source for [query], in whichever profile the home shows, among the sources of the extension
     * [extensionFilter] names when it does.
     */
    @Serializable
    data class GlobalSearch(val query: String, val extensionFilter: String?) : HomeDestination

    /**
     * What a link handed to the app opens, such as a launch's, in whichever profile the home shows: as on Android,
     * links carry no profile.
     */
    @Serializable
    data class Link(val link: AppLink) : HomeDestination
}
