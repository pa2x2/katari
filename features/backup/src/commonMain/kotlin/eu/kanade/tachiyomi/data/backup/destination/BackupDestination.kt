package eu.kanade.tachiyomi.data.backup.destination

import androidx.compose.ui.graphics.vector.ImageVector
import dev.icerock.moko.resources.StringResource
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.storage.DocumentUri
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_set_up

/**
 * A place backups go and are restored from, such as the storage location's folder or a sync server. Destinations are
 * contributed into a set and everything else (automatic backups, their settings, Create backup and Restore backup)
 * treats them alike, so a new destination is one more class rather than a branch in each of those.
 *
 * Every destination keeps only this device's newest backups, as many as its keep setting says.
 */
interface BackupDestination {
    /** Never changes: settings and status are kept under it. */
    val id: String
    val name: StringResource
    val icon: ImageVector

    /** Whether saving here needs the network, which the platform's delivery work then waits for. */
    val needsNetwork: Boolean

    /** Where its backups are, or why it can't take any yet. */
    fun place(): Flow<BackupDestinationPlace>

    /**
     * Whether a backup made now may go here. Each destination has its own rule (D002): a sync server only takes one
     * while the device has every change, so it never stores an older state than the server's.
     */
    suspend fun readiness(): BackupReadiness

    /**
     * Stores [backup] here, then deletes this device's oldest backups past the newest [keep].
     *
     * @throws BackupDestinationUnreachable when the destination can't be reached now and a later try may work.
     */
    suspend fun save(backup: OutgoingBackup, keep: Int)

    /** Its backups, newest first. */
    suspend fun backups(): List<StoredBackup>

    /** A document restoring can read [backup] from, downloading it first where it isn't on this device. */
    suspend fun fetch(backup: StoredBackup): DocumentUri

    suspend fun delete(backup: StoredBackup)
}

sealed interface BackupDestinationPlace {
    /**
     * [description] says where, such as a folder's path or a server's address. [link] opens the place outside Katari,
     * where the person can see its backups as they are kept: the folder in the system's file manager, or the server's or
     * Drive's web page; null where there is none.
     */
    data class Ready(val description: String, val link: String? = null) : BackupDestinationPlace

    /**
     * [isProblem] for a set-up that stopped working, such as a sign-in the service no longer takes, which the person
     * should look into; [action] names what sets it up again.
     */
    data class NeedsSetup(
        val reason: StringResource,
        val isProblem: Boolean = false,
        val action: StringResource = MR.strings.action_set_up,
    ) : BackupDestinationPlace
}

sealed interface BackupReadiness {
    data object Ready : BackupReadiness

    data class Waiting(val reason: StringResource) : BackupReadiness
}

/** A destination that couldn't be reached, such as a server while offline; trying again later may work. */
class BackupDestinationUnreachable(message: String?, cause: Throwable? = null) : Exception(message, cause)
