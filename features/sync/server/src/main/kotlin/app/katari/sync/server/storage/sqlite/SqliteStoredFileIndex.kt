package app.katari.sync.server.storage.sqlite

import app.katari.sync.server.file.FileTotals
import app.katari.sync.server.file.StoredFile
import app.katari.sync.server.file.StoredFileIndex
import app.katari.sync.server.file.UnlistedFile

internal class SqliteStoredFileIndex(database: SyncServerDatabase) : StoredFileIndex {
    private val queries = database.stored_filesQueries

    override fun record(file: StoredFile, size: Long, claimedAtMillis: Long) {
        queries.upsert(
            accountId = file.accountId,
            category = file.category,
            sha256 = file.sha256,
            size = size,
            claimedAt = claimedAtMillis,
        )
    }

    override fun claim(file: StoredFile, claimedAtMillis: Long): Boolean = queries.claim(
        claimedAt = claimedAtMillis,
        accountId = file.accountId,
        category = file.category,
        sha256 = file.sha256,
    ).value > 0

    override fun contains(file: StoredFile): Boolean =
        queries.contains(file.accountId, file.category, file.sha256).executeAsOne()

    override fun noteUnlisted(atMillis: Long) {
        queries.markUnlisted(atMillis)
        queries.markListed()
    }

    override fun unlistedBefore(beforeMillis: Long): List<StoredFile> =
        queries.unlistedBefore(beforeMillis, ::StoredFile).executeAsList()

    override fun removeIfUnlistedBefore(file: StoredFile, beforeMillis: Long): Boolean =
        queries.deleteIfUnlistedBefore(
            accountId = file.accountId,
            category = file.category,
            sha256 = file.sha256,
            before = beforeMillis,
        ).value > 0

    override fun unlisted(accountId: Long, claimedBeforeMillis: Long): List<UnlistedFile> =
        queries.unlisted(accountId, claimedBeforeMillis) { category, sha256, size ->
            UnlistedFile(StoredFile(accountId, category, sha256), size)
        }.executeAsList()

    override fun remove(file: StoredFile) {
        queries.delete(file.accountId, file.category, file.sha256)
    }

    override fun referencedTotals(accountId: Long): FileTotals = queries.referencedTotals(accountId) { count, bytes ->
        FileTotals(files = count, bytes = bytes ?: 0)
    }.executeAsOne()

    override fun removeAccount(accountId: Long) {
        queries.deleteAccount(accountId)
    }
}
