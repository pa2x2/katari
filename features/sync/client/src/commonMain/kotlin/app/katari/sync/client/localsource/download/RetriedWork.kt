package app.katari.sync.client.localsource.download

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * Does [work] after each of [news], and again by itself, later each time, while it returns false. Goes on until
 * cancelled.
 */
internal suspend fun workOn(news: Flow<*>, work: suspend () -> Boolean) = coroutineScope {
    val heard = Channel<Unit>(Channel.CONFLATED)
    launch { news.collect { heard.trySend(Unit) } }
    var wait = Duration.INFINITE
    while (true) {
        withTimeoutOrNull(wait) { heard.receive() }
        wait = when {
            work() -> Duration.INFINITE
            wait == Duration.INFINITE -> FIRST_WAIT
            else -> minOf(wait * 2, LONGEST_WAIT)
        }
    }
}

private val FIRST_WAIT = 1.minutes
private val LONGEST_WAIT = 60.minutes
