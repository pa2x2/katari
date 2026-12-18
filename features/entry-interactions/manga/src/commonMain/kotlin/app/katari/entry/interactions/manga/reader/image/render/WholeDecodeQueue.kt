package app.katari.entry.interactions.manga.reader.image.render

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred

/**
 * Lets whole-page decodes run [slots] at a time while the pixels they decode add up to no more than [bytes], the most
 * urgent first. A decode can't be stopped once it runs, so the one let in next is chosen only when a slot frees up, by
 * how urgent its page is by then: a page the reader has scrolled past while it waited gives way to the one now on
 * screen. A decode larger than [bytes] runs once it is alone.
 */
internal class WholeDecodeQueue(private val slots: Int, private val bytes: Long) {
    private val lock = Any()
    private val waiting = mutableListOf<Turn>()
    private var running = 0
    private var runningBytes = 0L

    /**
     * Runs [decode], which decodes [bytes] of pixels, once its turn comes. [urgency] is read each time a turn is given:
     * the lowest goes first, and equal ones in the order they asked.
     */
    suspend fun <T> run(bytes: Long, urgency: () -> Int, decode: suspend () -> T): T {
        val turn = Turn(bytes, urgency)
        synchronized(lock) {
            waiting += turn
            letIn()
        }
        try {
            turn.given.await()
        } catch (e: CancellationException) {
            synchronized(lock) {
                // Given at the moment the caller left, so it is handed on
                if (!waiting.remove(turn)) finish(turn)
            }
            throw e
        }
        try {
            return decode()
        } finally {
            synchronized(lock) { finish(turn) }
        }
    }

    private fun finish(turn: Turn) {
        running--
        runningBytes -= turn.bytes
        letIn()
    }

    private fun letIn() {
        while (running < slots && waiting.isNotEmpty()) {
            val next = waiting.minBy { it.urgency() }
            if (running > 0 && runningBytes + next.bytes > bytes) return
            waiting.remove(next)
            running++
            runningBytes += next.bytes
            next.given.complete(Unit)
        }
    }

    private class Turn(val bytes: Long, val urgency: () -> Int) {
        val given = CompletableDeferred<Unit>()
    }
}
