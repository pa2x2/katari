package app.katari.entry.interactions.manga.reader.image.memory

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Frees a page's native memory with [free] away from the calling thread: unmapping what a decoded page leaves takes
 * milliseconds, tens of them for a tall page, which on the main thread drops frames as pages leave the screen.
 */
internal fun releaseInBackground(free: () -> Unit) {
    releases.launch { free() }
}

private val releases = CoroutineScope(SupervisorJob() + Dispatchers.Default)
