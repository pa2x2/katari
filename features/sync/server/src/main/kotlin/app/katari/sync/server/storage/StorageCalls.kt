package app.katari.sync.server.storage

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The threads service calls run on: they read or write the database, waiting up to its busy timeout for the one
 * writer, and may hash a password. Capped well below the 64 threads of [Dispatchers.IO], which the HTTP engine reads
 * and writes every connection on, so calls waiting for the database never hold the threads the engine needs to
 * answer them, or to keep live channels answering pings.
 */
internal val StorageThreads: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(16)

/** Runs a service call on [StorageThreads], off the request threads. */
internal suspend fun <T> storage(block: () -> T): T = withContext(StorageThreads) { block() }
