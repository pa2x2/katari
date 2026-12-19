package app.katari.entry.interactions.runtime.usage

import kotlinx.coroutines.currentCoroutineContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * The time spent waiting on a source to answer while something opens: the extension's requests and the site's
 * responses. Waits that overlap count once, so it never exceeds the time they span. A wait still going counts up to
 * now. Time is read from [clock], which a session's opening stops while it waits on the user.
 *
 * Code that knows what it opens measures with [measure]. Code deep in a shared path, which other callers reach without
 * anything to time, measures with [waitingOnSource] instead, and the opening coroutine carries the wait in its context.
 */
class SourceWait(private val clock: TimeSource) : AbstractCoroutineContextElement(SourceWait) {
    companion object Key : CoroutineContext.Key<SourceWait>

    private var waiting = 0
    private var since: TimeMark? = null
    private var done = Duration.ZERO

    val total: Duration
        get() = synchronized(this) { done + (since?.elapsedNow() ?: Duration.ZERO) }

    inline fun <T> measure(block: () -> T): T {
        begin()
        try {
            return block()
        } finally {
            end()
        }
    }

    @PublishedApi
    internal fun begin() = synchronized(this) {
        if (waiting++ == 0) since = clock.markNow()
    }

    @PublishedApi
    internal fun end() = synchronized(this) {
        if (--waiting == 0) {
            done += checkNotNull(since).elapsedNow()
            since = null
        }
    }
}

/** Runs [block], a call to the source, as a wait of the [SourceWait] the calling coroutine carries, if any. */
suspend inline fun <T> waitingOnSource(block: () -> T): T {
    val wait = currentCoroutineContext()[SourceWait] ?: return block()
    return wait.measure(block)
}
