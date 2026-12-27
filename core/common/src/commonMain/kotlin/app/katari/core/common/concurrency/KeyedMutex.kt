package app.katari.core.common.concurrency

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Lets one piece of work happen at a time for each key, such as for each file, while work on other keys goes on. */
class KeyedMutex<K : Any> {
    private val mutexes = HashMap<K, SharedMutex>()

    suspend fun <T> withLock(key: K, block: suspend () -> T): T {
        val shared = synchronized(mutexes) { mutexes.getOrPut(key, ::SharedMutex).also { it.users++ } }
        return try {
            shared.mutex.withLock { block() }
        } finally {
            synchronized(mutexes) {
                shared.users--
                if (shared.users == 0) mutexes.remove(key)
            }
        }
    }

    private class SharedMutex {
        val mutex = Mutex()
        var users = 0
    }
}
