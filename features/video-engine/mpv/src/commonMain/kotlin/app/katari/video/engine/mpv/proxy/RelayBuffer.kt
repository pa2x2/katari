package app.katari.video.engine.mpv.proxy

import java.io.IOException
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * What the proxy has read of a body from the host and not yet written to mpv. The host's side fills it on the thread
 * that reads the body while [drainTo] writes it to mpv on another, so reading doesn't wait for mpv until it holds
 * [capacity] bytes.
 *
 * Once it has waited for room ([waitedForRoom]), the host's data piles up in the socket while mpv catches up, and later
 * reads return it at once instead of at the network's pace.
 */
internal class RelayBuffer(private val capacity: Long) {
    private val lock = ReentrantLock()
    private val changed = lock.newCondition()
    private val chunks = ArrayDeque<ByteArray>()
    private var held = 0L
    private var ended = false
    private var drained = false
    private var mpvFailure: IOException? = null

    @Volatile
    var waitedForRoom = false
        private set

    /** Adds [count] bytes of [bytes], waiting while it is full. Throws what failed writing to mpv, as mpv went. */
    fun put(bytes: ByteArray, count: Int): Unit = lock.withLock {
        while (held >= capacity && !drained) {
            waitedForRoom = true
            awaitChange()
        }
        mpvFailure?.let { throw it }
        if (drained) throw IOException("mpv stopped reading the body")
        chunks.addLast(bytes.copyOf(count))
        held += count
        changed.signalAll()
    }

    /** The host's side is done: [drainTo] stops once it wrote what is held. */
    fun end(): Unit = lock.withLock {
        ended = true
        changed.signalAll()
    }

    /** Writes what it holds to [output] as [body] until the host's side ended or mpv went. */
    fun drainTo(output: MpvConnectionOutput, body: RelayedBody) {
        try {
            while (true) {
                val chunk = lock.withLock {
                    while (chunks.isEmpty() && !ended) awaitChange()
                    chunks.removeFirstOrNull()?.also {
                        held -= it.size
                        changed.signalAll()
                    }
                } ?: break
                output.write(chunk)
                body.wrote(chunk.size)
            }
        } catch (e: IOException) {
            lock.withLock { mpvFailure = e }
        } finally {
            lock.withLock {
                drained = true
                changed.signalAll()
            }
        }
    }

    /** Waits until [drainTo] is done; throws what failed it. */
    fun awaitDrained(): Unit = lock.withLock {
        while (!drained) awaitChange()
        mpvFailure?.let { throw it }
    }

    // The proxy closing interrupts its threads.
    private fun awaitChange() {
        try {
            changed.await()
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IOException("The stream proxy closed")
        }
    }
}
