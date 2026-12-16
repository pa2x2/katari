package app.katari.model.engine.gpu

import java.io.File
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Keeps [marker] while any net runs on the GPU, naming the process, so the next start can tell a GPU run that never
 * finished, and whether its process crashed.
 *
 * A quit waits for the runs in flight and starts no more: exiting tears ncnn's GPU instance down, and a net still
 * running on it then crashes the quitting process.
 */
class GpuRuns(private val marker: File, private val endings: ProcessEndings) {
    private val lock = ReentrantLock()
    private val idle = lock.newCondition()
    private var running = 0
    private var quitting = false

    init {
        endings.onQuit(::quit)
    }

    fun <T> around(block: () -> T): T {
        begin()
        try {
            return block()
        } finally {
            end()
        }
    }

    /** Whether an earlier process crashed during a GPU run; that run is forgotten either way. */
    fun crashedEarlier(): Boolean {
        lock.withLock {
            if (running > 0 || !marker.exists()) return false
            val processId = marker.readText().trim().toLongOrNull()
            marker.delete()
            return processId != null && processId != endings.currentProcessId && endings.crashed(processId)
        }
    }

    private fun begin() {
        lock.withLock {
            // The thread waits here until the process ends
            while (quitting) idle.awaitUninterruptibly()
            if (running++ == 0) marker.writeText(endings.currentProcessId.toString())
        }
    }

    private fun end() {
        lock.withLock {
            if (--running == 0) {
                marker.delete()
                idle.signalAll()
            }
        }
    }

    private fun quit() {
        lock.withLock {
            quitting = true
            while (running > 0) idle.awaitUninterruptibly()
            marker.delete()
        }
    }
}
