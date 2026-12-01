package app.katari.sync.server.storage.sqlite

import app.katari.sync.server.resetcode.ResetCodeStore

internal class SqliteResetCodeStore(database: SyncServerDatabase) : ResetCodeStore {
    private val queries = database.reset_codesQueries

    override fun replace(accountId: Long, codeHash: ByteArray, expiresAtMillis: Long) {
        queries.replace(codeHash = codeHash, accountId = accountId, expiresAt = expiresAtMillis)
    }

    override fun accountOf(codeHash: ByteArray, nowMillis: Long): Long? =
        queries.accountOf(codeHash, nowMillis).executeAsOneOrNull()

    override fun delete(codeHash: ByteArray) {
        queries.delete(codeHash)
    }

    override fun deleteExpired(nowMillis: Long) {
        queries.deleteExpired(nowMillis)
    }
}
