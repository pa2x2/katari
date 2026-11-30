package app.katari.sync.server.retention

import app.katari.sync.server.storage.ServerStorage
import io.ktor.util.logging.KtorSimpleLogger

/**
 * Gives the database's free space back to the file system once it is a large part of the file. SQLite keeps the pages
 * that deleted data leaves free for reuse, so deleting an account or its synced data, or retention dropping a large
 * backlog, would otherwise leave the file at its largest for good. Compacting holds the write lock while it rewrites
 * the file, which is why it waits until the space is worth it.
 */
class StorageCompaction(private val storage: ServerStorage) {
    private val log = KtorSimpleLogger("app.katari.sync.server.retention")

    fun sweep() {
        val before = storage.space()
        if (before.freeBytes * FREE_SHARE_DIVISOR < before.bytes) return
        storage.compact()
        log.info("Compacted the database from ${before.bytes.inMebibytes()} to ${storage.space().bytes.inMebibytes()}")
    }

    private fun Long.inMebibytes() = "%.1f MiB".format(this / (1024.0 * 1024))

    private companion object {
        // Free pages are reused as data grows again, so less than a quarter of the file isn't worth a rewrite.
        const val FREE_SHARE_DIVISOR = 4
    }
}
