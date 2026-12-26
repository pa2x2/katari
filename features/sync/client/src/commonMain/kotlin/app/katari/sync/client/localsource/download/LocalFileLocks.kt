package app.katari.sync.client.localsource.download

import app.katari.core.common.concurrency.KeyedMutex
import app.katari.sync.client.kind.localtitle.LocalTitleId
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/** Lets only one piece of work at a time put a file of a local title in its place here, or take it away. */
@Inject
@SingleIn(AppScope::class)
class LocalFileLocks {
    private val files = KeyedMutex<Pair<LocalTitleId, String>>()

    suspend fun <T> withLock(title: LocalTitleId, path: String, block: suspend () -> T): T =
        files.withLock(title to path, block)
}
