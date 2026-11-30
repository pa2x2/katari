package app.katari.sync.server.storage.sqlite

import app.katari.sync.server.invite.InviteStore
import app.katari.sync.server.invite.PendingInvite

internal class SqliteInviteStore(database: SyncServerDatabase) : InviteStore {
    private val queries = database.invitesQueries

    override fun insert(codeHash: ByteArray, expiresAtMillis: Long, note: String?) {
        queries.insert(codeHash = codeHash, expiresAt = expiresAtMillis, note = note)
    }

    override fun isUnexpired(codeHash: ByteArray, nowMillis: Long): Boolean =
        queries.countUnexpired(codeHash, nowMillis).executeAsOne() > 0

    override fun unexpired(nowMillis: Long): List<PendingInvite> =
        queries.unexpired(nowMillis) { id, expiresAt, note -> PendingInvite(id, expiresAt, note) }.executeAsList()

    override fun take(codeHash: ByteArray, nowMillis: Long): Boolean = queries.delete(codeHash, nowMillis).value > 0

    override fun cancel(id: Long, nowMillis: Long): Boolean = queries.deleteById(id, nowMillis).value > 0

    override fun deleteExpired(nowMillis: Long) {
        queries.deleteExpired(nowMillis)
    }
}
