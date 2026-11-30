package app.katari.sync.server.backup

import app.katari.sync.protocol.backup.BackupKind
import app.katari.sync.server.file.FileTotals

/** The index of the backups accounts keep; their contents are in [app.katari.sync.server.file.FileContentStore]. */
interface AccountBackupStore {
    /** Adds a backup to [deviceId]'s set, or to the uploaded ones when it is null, and returns its id. */
    fun add(accountId: Long, deviceId: Long?, kind: BackupKind, madeAtMillis: Long, size: Long, profiles: Int?): Long

    /** Newest first. */
    fun ofAccount(accountId: Long): List<KeptBackup>

    fun exists(accountId: Long, id: Long): Boolean

    /** The ids of [deviceId]'s backups past its newest [keep]. */
    fun pastNewest(accountId: Long, deviceId: Long, keep: Int): List<Long>

    fun remove(accountId: Long, id: Long)

    fun totals(accountId: Long): FileTotals
}

/** [deviceName] is null for an uploaded backup, and for one whose device's row is gone. */
data class KeptBackup(
    val id: Long,
    val deviceId: Long?,
    val deviceName: String?,
    val deviceRemoved: Boolean,
    val kind: BackupKind,
    val madeAtMillis: Long,
    val size: Long,
    val profiles: Int?,
)
