package app.katari.entry.interactions.durable

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull

/** Delivers pending records from the start of the process: at once after a [wake], and otherwise every minute. */
internal class EntryDurableRetryLoop {
    private val wakes = Channel<Unit>(Channel.CONFLATED)

    fun wake() {
        val _ = wakes.trySend(Unit)
    }

    suspend fun run(deliverPending: suspend () -> Unit) {
        while (currentCoroutineContext().isActive) {
            try {
                deliverPending()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Host-level failure leaves every record durable for the next pass.
            }
            withTimeoutOrNull(RETRY_DELAY_MILLIS) { wakes.receive() }
        }
    }

    companion object {
        const val RETRY_DELAY_MILLIS = 60_000L
    }
}
