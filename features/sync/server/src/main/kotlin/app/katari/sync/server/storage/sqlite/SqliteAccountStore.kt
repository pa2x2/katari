package app.katari.sync.server.storage.sqlite

import app.katari.sync.server.account.Account
import app.katari.sync.server.account.AccountStorage
import app.katari.sync.server.account.AccountStore
import app.katari.sync.server.account.AccountSummary
import app.katari.sync.server.file.FileTotals
import app.katari.sync.server.localtitle.localTitleKeys
import app.katari.sync.server.record.RecordStore

internal class SqliteAccountStore(
    private val database: SyncServerDatabase,
    private val records: RecordStore,
) : AccountStore {
    private val queries = database.accountsQueries
    private val summaries = database.account_summariesQueries

    override fun count(): Long = queries.count().executeAsOne()

    override fun create(username: String, passwordHash: String, isAdmin: Boolean, createdAtMillis: Long): Account =
        database.transactionWithResult {
            queries.insert(username, passwordHash, isAdmin, createdAtMillis)
            Account(
                id = queries.lastInsertedId().executeAsOne(),
                username = username,
                passwordHash = passwordHash,
                isAdmin = isAdmin,
                isDisabled = false,
            )
        }

    override fun byUsername(username: String): Account? = queries.byUsername(username, ::Account).executeAsOneOrNull()

    override fun byId(id: Long): Account? = queries.byId(id, ::Account).executeAsOneOrNull()

    override fun ids(): List<Long> = queries.ids().executeAsList()

    override fun setPasswordHash(id: Long, passwordHash: String) {
        queries.setPasswordHash(passwordHash = passwordHash, id = id)
    }

    override fun setDisabled(id: Long, disabled: Boolean) {
        queries.setDisabled(isDisabled = disabled, id = id)
    }

    override fun setAdmin(id: Long, admin: Boolean) {
        queries.setAdmin(isAdmin = admin, id = id)
    }

    override fun setStorageLimit(id: Long, bytes: Long?) {
        queries.setStorageLimit(bytes = bytes, id = id)
    }

    override fun storageLeft(id: Long): Long? = summaries.storageLeft(id).executeAsOneOrNull()?.bytes

    override fun countEnabledAdmins(): Long = queries.countEnabledAdmins().executeAsOne()

    override fun delete(id: Long) {
        queries.delete(id)
    }

    override fun summaries(): List<AccountSummary> = summaries.all(::AccountSummary).executeAsList()

    override fun summary(id: Long): AccountSummary? = summaries.byId(id, ::AccountSummary).executeAsOneOrNull()

    override fun storage(id: Long): AccountStorage = AccountStorage(
        recordBytes = summaries.storedRecordBytes(id).executeAsOne(),
        files = summaries.storedFilesByCategory(id) { category, files, bytes ->
            category to FileTotals(files, bytes)
        }.executeAsList().toMap(),
        localTitles = records.localTitleKeys(id).size.toLong(),
        backups = database.backupsQueries.totals(id) { backups, bytes ->
            FileTotals(backups, bytes ?: 0)
        }.executeAsOne(),
    )
}
