package eu.kanade.tachiyomi.data.backup.create

import eu.kanade.tachiyomi.data.backup.destination.BackupDelivery
import tachiyomi.domain.storage.DocumentUri

/** Where making and delivering backups reports how far it got and how it ended: the app's notifications. */
interface BackupCreationReporter {
    fun onBackupProgress(progress: BackupCreationProgress)

    /** No backup is being made any more, however the last one ended. */
    fun onBackupEnded()

    /** A backup the person made is in the document they picked, [document]. */
    fun onBackupCreated(document: DocumentUri)

    /** A backup the person made couldn't be made, for [error]. */
    fun onBackupFailed(error: String?)

    /** How a destination's delivery ended, which its notice and a manual backup's outcome follow. */
    fun onDelivery(delivery: BackupDelivery)
}
