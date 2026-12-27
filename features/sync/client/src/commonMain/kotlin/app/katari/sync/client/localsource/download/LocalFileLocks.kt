package app.katari.sync.client.localsource.download

import app.katari.core.common.concurrency.KeyedMutex
import app.katari.sync.records.localtitle.LocalTitleId
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * Lets only one piece of work at a time put a file of a local title in its place here or take it away, and only one at
 * a time make folders for them.
 */
@Inject
@SingleIn(AppScope::class)
class LocalFileLocks {
    private val files = KeyedMutex<Pair<LocalTitleId, String>>()
    private val folders = Mutex()

    /** How many files of each title are being worked on. */
    private val worked = ConcurrentHashMap<LocalTitleId, Int>()

    suspend fun <T> withLock(title: LocalTitleId, path: String, block: suspend () -> T): T =
        files.withLock(title to path) {
            val _ = worked.merge(title, 1, Int::plus)
            try {
                block()
            } finally {
                val _ = worked.computeIfPresent(title) { _, files -> (files - 1).takeIf { it > 0 } }
            }
        }

    /** Where two files need the same new folder at once, Android's storage would fail one or make a second folder. */
    suspend fun <T> withFolderLock(block: () -> T): T = folders.withLock { block() }

    /** Runs [clean], which deletes empty folders of [title], unless a file on its way here may need one of them. */
    suspend fun cleanFolders(title: LocalTitleId, clean: () -> Unit) = folders.withLock {
        if (!worked.containsKey(title)) clean()
    }
}
