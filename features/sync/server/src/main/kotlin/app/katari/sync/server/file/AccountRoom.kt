package app.katari.sync.server.file

import app.katari.sync.server.retention.UnreferencedFileRetention
import app.katari.sync.server.storage.ServerStorage
import kotlin.time.Clock

/**
 * How much more each account can store. The files [UnreferencedFileRetention] keeps a day longer only in case their
 * records come back give way to new ones, so that deleting a title makes room at once.
 */
class AccountRoom(
    private val storage: ServerStorage,
    private val content: FileContentStore,
    private val clock: Clock,
) {
    /** In bytes, below zero past the account's limit; null for no limit. */
    fun left(accountId: Long): Long? = storage.accounts.storageLeft(accountId)
        ?.let { left -> left + unlisted(accountId).sumOf { it.size } }

    /**
     * Whether [bytes] more fit, removing the files that give way for them if so. Must run inside a transaction.
     */
    fun make(accountId: Long, bytes: Long): Boolean {
        var left = storage.accounts.storageLeft(accountId) ?: return true
        if (bytes <= left) return true
        val unlisted = unlisted(accountId)
        if (bytes > left + unlisted.sumOf { it.size }) return false
        for (file in unlisted) {
            if (bytes <= left) break
            storage.files.remove(file.file)
            content.delete(file.file)
            left += file.size
        }
        return true
    }

    private fun unlisted(accountId: Long): List<UnlistedFile> =
        storage.files.unlisted(accountId, (clock.now() - UnreferencedFileRetention.GRACE).toEpochMilliseconds())
}
