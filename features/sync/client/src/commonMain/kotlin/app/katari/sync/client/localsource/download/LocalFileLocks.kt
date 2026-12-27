package app.katari.sync.client.localsource.download

import app.katari.core.common.concurrency.KeyedMutex
import app.katari.sync.records.localtitle.LocalTitleId
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Lets only one piece of work at a time put a file of a local title in its place here or take it away, and only one at
 * a time make folders for them.
 */
@Inject
@SingleIn(AppScope::class)
class LocalFileLocks {
    private val files = KeyedMutex<Pair<LocalTitleId, String>>()
    private val folders = Mutex()

    suspend fun <T> withLock(title: LocalTitleId, path: String, block: suspend () -> T): T =
        files.withLock(title to path, block)

    /** Where two files need the same new folder at once, Android's storage would fail one or make a second folder. */
    suspend fun <T> withFolderLock(block: () -> T): T = folders.withLock { block() }
}
