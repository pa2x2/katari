package app.katari.core.common.concurrency

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred

/**
 * Lets one run of heavy work happen at a time, such as model inference, which saturates the processor and holds large
 * buffers, so concurrent runs would only compete. When the turn frees, the longest-waiting caller whose result is on
 * screen at that moment goes next, and otherwise the longest-waiting caller. Work done in parts, such as an image's
 * tiles, hands the turn to work on screen between its parts ([Turn.yieldToScreen]); other work runs to its end.
 */
class WorkTurns {
    private val lock = Any()
    private var taken = false
    private val waiting = ArrayDeque<Waiter>()

    /**
     * Runs [block] once the turn is this caller's. [onScreen] tells whether its result is shown now; it is read each
     * time the turn frees while the caller waits, so work that comes on screen while waiting moves ahead.
     */
    suspend fun <T> withTurn(onScreen: () -> Boolean, block: suspend Turn.() -> T): T {
        val turn = Turn(onScreen)
        turn.acquire()
        try {
            return turn.block()
        } finally {
            if (turn.held) release()
        }
    }

    /** The turn a caller of [withTurn] holds. */
    inner class Turn internal constructor(private val onScreen: () -> Boolean) {
        /** False while this caller waits, having handed the turn on, so it doesn't free a turn another holds. */
        internal var held = false
            private set

        internal suspend fun acquire() {
            val waiter = synchronized(lock) {
                if (!taken) {
                    taken = true
                    held = true
                    return
                }
                Waiter(onScreen).also(waiting::addLast)
            }
            await(waiter)
        }

        /**
         * Hands the turn to the longest-waiting caller whose result is on screen, when one waits and this caller's
         * isn't, and waits to have it back, ahead of everyone who was waiting already.
         */
        suspend fun yieldToScreen() {
            val waiter = synchronized(lock) {
                if (onScreen()) return
                val next = waiting.firstOrNull { it.onScreen() } ?: return
                waiting -= next
                next.turn.complete(Unit)
                held = false
                Waiter(onScreen).also(waiting::addFirst)
            }
            await(waiter)
        }

        private suspend fun await(waiter: Waiter) {
            try {
                waiter.turn.await()
                held = true
            } catch (error: CancellationException) {
                // Cancelled right after being handed the turn: pass it on instead of leaving it held.
                val granted = synchronized(lock) { !waiting.remove(waiter) }
                if (granted) release()
                throw error
            }
        }
    }

    private fun release() {
        synchronized(lock) {
            val next = waiting.firstOrNull { it.onScreen() } ?: waiting.firstOrNull()
            if (next == null) {
                taken = false
            } else {
                waiting -= next
                next.turn.complete(Unit)
            }
        }
    }

    private class Waiter(val onScreen: () -> Boolean) {
        val turn = CompletableDeferred<Unit>()
    }
}
