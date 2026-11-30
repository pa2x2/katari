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
     * newest [keep]. Null when it is larger than the server takes.
     */
    suspend fun add(
        accountId: Long,
        device: DeviceId?,
        kind: BackupKind,
        madeAtMillis: Long,
        profiles: Int?,
        keep: Int?,
        bytes: ByteReadChannel,
    ): AccountBackup? {
        val upload = content.newUpload()
        try {
            val size = receiveUpload(bytes, upload, maxBackupBytes) ?: return null
            return withContext(StorageThreads) {
                val (id, past) = storage.transaction {
                    val id = storage.backups.add(accountId, device?.value, kind, madeAtMillis, size, profiles)
                    val past = if (device != null && keep != null) {
                        storage.backups.pastNewest(accountId, device.value, keep).onEach {
                            storage.backups.remove(accountId, it)
                        }
                    } else {
                        emptyList()
                    }
                    id to past
                }
                content.moveBackupIntoPlace(upload, accountId, id)
                past.forEach { content.deleteBackup(accountId, it) }
                storage.read { storage.backups.ofAccount(accountId) }.first { it.id == id }.toProtocol()
            }
        } finally {
            upload.deleteIfExists()
        }
    }

    /** A backup uploaded on the web page, which the server can't date, so it is dated by its arrival. */
    suspend fun upload(accountId: Long, bytes: ByteReadChannel): AccountBackup? = add(
        accountId = accountId,
        device = null,
        kind = BackupKind.UPLOADED,
        madeAtMillis = clock.now().toEpochMilliseconds(),
        profiles = null,
        keep = null,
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
