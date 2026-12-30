package eu.kanade.tachiyomi.data.backup.destination

import androidx.compose.ui.graphics.vector.ImageVector
import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.storage.DocumentUri

/** Something that holds backups to restore from: a [BackupDestination], or the ones Katari keeps by itself. */
interface BackupHolder {
    /** Never changes: settings and status are kept under it. */
    val id: String
    val name: StringResource
    val icon: ImageVector

    /** What Restore says under its backups; null when nothing needs saying. */
    val backupsNote: StringResource? get() = null

    /** Its backups, newest first. */
    suspend fun backups(): List<StoredBackup>

    /** A document restoring can read [backup] from, downloading it first where it isn't on this device. */
    suspend fun fetch(backup: StoredBackup): DocumentUri

    suspend fun delete(backup: StoredBackup)
}
