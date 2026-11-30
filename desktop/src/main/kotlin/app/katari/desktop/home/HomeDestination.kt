package app.katari.desktop.home

import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import eu.kanade.tachiyomi.ui.main.link.AppLink
import eu.kanade.tachiyomi.ui.stats.recap.period.StatisticsRecapPeriod

/**
 * A place in the window's home that something outside the window opens, such as a notification or a later launch, as
 * Android's notifications and links open the main activity with an intent. Those of a profile open in it, switching
 * to it first.
 */
sealed interface HomeDestination {
    data class Library(val profileId: Long) : HomeDestination

    data class Updates(val profileId: Long) : HomeDestination

    data class LibraryUpdateReport(val profileId: Long) : HomeDestination

    data class LibraryUpdateSettings(val profileId: Long) : HomeDestination

    data class Entry(val profileId: Long, val entryId: Long) : HomeDestination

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

    /**
     * What a link handed to the app opens, such as a launch's, in whichever profile the home shows: as on Android,
     * links carry no profile.
     */
    data class Link(val link: AppLink) : HomeDestination
}
