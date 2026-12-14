package app.katari.model.engine.gpu

import java.io.File

/**
 * Keeps [marker] while any net runs on the GPU, naming the process, so the next start can tell a GPU run that never
 * finished, and whether its process crashed.
 */
class GpuRuns(private val marker: File, private val endings: ProcessEndings) {
    private var running = 0

    init {
        endings.onQuit { synchronized(this) { marker.delete() } }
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
    @Synchronized
    fun crashedEarlier(): Boolean {
        if (running > 0 || !marker.exists()) return false
        val processId = marker.readText().trim().toLongOrNull()
        marker.delete()
        return processId != null && processId != endings.currentProcessId && endings.crashed(processId)
    }

    @Synchronized
    private fun begin() {
        if (running++ == 0) marker.writeText(endings.currentProcessId.toString())
    }

    @Synchronized
    private fun end() {
        if (--running == 0) marker.delete()
    }
}
