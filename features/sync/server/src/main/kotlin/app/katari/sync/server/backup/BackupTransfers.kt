package app.katari.sync.server.backup

import app.katari.sync.protocol.backup.AccountBackup
import app.katari.sync.protocol.backup.BackupKind
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.server.file.FileContentStore
import app.katari.sync.server.file.receiveUpload
import app.katari.sync.server.storage.ServerStorage
import app.katari.sync.server.storage.StorageThreads
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.withContext
import java.nio.file.Path
import kotlin.io.path.deleteIfExists
import kotlin.io.path.isRegularFile
import kotlin.time.Clock

/**
 * The backups an account keeps: each device's own set, which keeps only the newest backups the device asks for and
 * stays when the device is removed, and the ones uploaded on the web page, which stay until the person deletes them.
 * The index row is written before the file is moved into place, as [app.katari.sync.server.file.FileTransfers] does.
 */
class BackupTransfers(
    private val storage: ServerStorage,
    private val content: FileContentStore,
    private val clock: Clock,
    private val maxBackupBytes: Long,
) {
    /**
     * Adds a backup to [device]'s set, or to the uploaded ones when it is null, then deletes the set's oldest past the
     * newest [keep]. [announcedBytes] is how long the device said the backup is: a connection that drops midway ends
     * [bytes] as if they were all, which without it would keep half a backup in place of an older whole one.
     */
    suspend fun add(
        accountId: Long,
        device: DeviceId?,
        kind: BackupKind,
        madeAtMillis: Long,
        profiles: Int?,
        keep: Int?,
        announcedBytes: Long?,
        bytes: ByteReadChannel,
    ): BackupOutcome {
        val upload = content.newUpload()
        try {
            val size = receiveUpload(bytes, upload, maxBackupBytes) ?: return BackupOutcome.TooLarge
            if (announcedBytes != null && size != announcedBytes) return BackupOutcome.CutOff
            return withContext(StorageThreads) {
                val added = storage.transaction {
                    val id = storage.backups.add(accountId, device?.value, kind, madeAtMillis, size, profiles)
                    val past = if (device != null && keep != null) {
                        storage.backups.pastNewest(accountId, device.value, keep)
                    } else {
                        emptyList()
                    }
                    if (hasRoomWithout(accountId, past)) {
                        past.forEach { storage.backups.remove(accountId, it) }
                        Added(id, past)
                    } else {
                        storage.backups.remove(accountId, id)
                        null
                    }
                } ?: return@withContext BackupOutcome.StorageFull
                content.moveBackupIntoPlace(upload, accountId, added.id)
                added.past.forEach { content.deleteBackup(accountId, it) }
                val backup = storage.read { storage.backups.ofAccount(accountId) }.first { it.id == added.id }
                BackupOutcome.Added(backup.toProtocol())
            }
        } finally {
            upload.deleteIfExists()
        }
    }

    /** Whether what the account holds fits in what it can store once the [removed] backups are gone. */
    private fun hasRoomWithout(accountId: Long, removed: List<Long>): Boolean {
        val left = storage.accounts.storageLeft(accountId) ?: return true
        if (left >= 0) return true
        return left + storage.backups.ofAccount(accountId).filter { it.id in removed }.sumOf { it.size } >= 0
    }

    private class Added(val id: Long, val past: List<Long>)

    /** A backup uploaded on the web page, which the server can't date, so it is dated by its arrival. */
    suspend fun upload(accountId: Long, bytes: ByteReadChannel): BackupOutcome = add(
        accountId = accountId,
        device = null,
        kind = BackupKind.UPLOADED,
        madeAtMillis = clock.now().toEpochMilliseconds(),
        profiles = null,
        keep = null,
        // The form around the file ends with a boundary, which one cut off lacks and fails for
        announcedBytes = null,
        bytes = bytes,
    )

    fun list(accountId: Long): List<AccountBackup> =
        storage.read { storage.backups.ofAccount(accountId) }.map { it.toProtocol() }

    /** Null when the account has no such backup. */
    fun download(accountId: Long, id: Long): Path? = storage.read { storage.backups.exists(accountId, id) }
        .takeIf { it }
        ?.let { content.backupPath(accountId, id) }
        ?.takeIf { it.isRegularFile() }

    /** Returns whether the account had the backup. */
    fun delete(accountId: Long, id: Long): Boolean {
        val existed = storage.transaction {
            storage.backups.exists(accountId, id).also { if (it) storage.backups.remove(accountId, id) }
        }
        if (existed) content.deleteBackup(accountId, id)
        return existed
    }

    private fun KeptBackup.toProtocol() = AccountBackup(
        id = id,
        device = deviceId?.let(::DeviceId),
        deviceName = deviceName.orEmpty(),
        deviceRemoved = deviceRemoved,
        kind = kind,
        madeAtMillis = madeAtMillis,
        size = size,
        profiles = profiles ?: 0,
    )
}

sealed interface BackupOutcome {
    data class Added(val backup: AccountBackup) : BackupOutcome

    /** Larger than the server takes; nothing was kept. */
    data object TooLarge : BackupOutcome

    /** The connection dropped before all of it came; nothing was kept. */
    data object CutOff : BackupOutcome

    /** It doesn't fit in what the account can store, so the backups it had all stay. */
    data object StorageFull : BackupOutcome
}
