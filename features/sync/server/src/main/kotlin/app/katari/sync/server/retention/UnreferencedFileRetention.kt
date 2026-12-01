package app.katari.sync.server.retention

import app.katari.sync.server.file.FileContentStore
import app.katari.sync.server.storage.ServerStorage
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/**
 * Removes files no live record lists once [GRACE] has passed since they were last uploaded or claimed, so a file
 * uploaded or claimed for a record still being pushed survives until the push lands.
 */
class UnreferencedFileRetention(
    private val storage: ServerStorage,
    private val content: FileContentStore,
    private val clock: Clock,
) {
    /** How many files it removed. */
    fun sweep(): Int {
        val before = clock.now().minus(GRACE).toEpochMilliseconds()
        return storage.files.unreferencedClaimedBefore(before).count { file ->
            // Checked again under the write lock: a claim or a push may have come in since the list was read.
            storage.transaction {
                storage.files.removeIfUnreferencedClaimedBefore(file, before).also { if (it) content.delete(file) }
            }
        }
    }

    companion object {
        val GRACE = 1.days
    }
}
