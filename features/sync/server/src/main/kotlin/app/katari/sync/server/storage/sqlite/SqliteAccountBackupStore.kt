package app.katari.sync.server.storage.sqlite

import app.katari.sync.protocol.backup.BackupKind
import app.katari.sync.server.backup.AccountBackupStore
import app.katari.sync.server.backup.KeptBackup
import app.katari.sync.server.file.FileTotals

internal class SqliteAccountBackupStore(database: SyncServerDatabase) : AccountBackupStore {
    private val queries = database.backupsQueries

    override fun add(
        accountId: Long,
        deviceId: Long?,
        kind: BackupKind,
        madeAtMillis: Long,
        size: Long,
        profiles: Int?,
    ): Long = queries.transactionWithResult {
        queries.insert(accountId, deviceId, kind, madeAtMillis, size, profiles?.toLong())
        queries.lastInsertedId().executeAsOne()
    }

    override fun ofAccount(accountId: Long): List<KeptBackup> = queries.ofAccount(accountId) {
            id,
            deviceId,
            deviceName,
            deviceRemoved,
            kind,
            madeAt,
            size,
            profiles,
        ->
        KeptBackup(id, deviceId, deviceName, deviceRemoved == true, kind, madeAt, size, profiles?.toInt())
    }.executeAsList()

    override fun exists(accountId: Long, id: Long): Boolean = queries.exists(accountId, id).executeAsOne()

    override fun pastNewest(accountId: Long, deviceId: Long, keep: Int): List<Long> =
        queries.pastNewest(accountId, deviceId, keep.toLong()).executeAsList()

    override fun remove(accountId: Long, id: Long) {
        queries.delete(accountId, id)
    }

    override fun totals(accountId: Long): FileTotals = queries.totals(accountId) { backups, bytes ->
        FileTotals(files = backups, bytes = bytes ?: 0)
    }.executeAsOne()
}
