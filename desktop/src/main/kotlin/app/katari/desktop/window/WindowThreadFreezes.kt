package app.katari.desktop.window

import app.katari.telemetry.Telemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import logcat.LogPriority
import logcat.asLog
import tachiyomi.core.common.util.system.logcat
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Notices each time the window thread, which runs the app's input, composition and drawing, works on one event for so
 * long that the window visibly stands still, which no exception tells of. One of [NOTICEABLE] or more goes to the app's
 * log on this computer once it ends, with the thread's stack from when it was noticed and how many classes it loaded,
 * the usual cost of a screen's first opening. One of [NOT_RESPONDING] is reported as well, as Android reports an app
 * that stops responding, once however long it lasts.
 */
internal object WindowThreadFreezes {
    /** Watches until cancelled, once the display backend has started. */
    suspend fun watch() {
        val queue = WindowThreadQueue.installed ?: return
        runInterruptible(Dispatchers.IO) {
            while (true) {
                val work = queue.awaitWork()
                if (work.lasts(NOTICEABLE)) follow(work)
            }
        }
    }

    private fun follow(work: WindowThreadQueue.Work) {
        val stack = work.thread.stackTrace
        // It waits for the display, which draws no frames of a window it doesn't show
        val waitsForDisplay = stack.firstOrNull()?.methodName == SWAP_BUFFERS
        if (work.lasts(NOT_RESPONDING)) {
            Telemetry.recordException(WindowThreadFrozen(NOT_RESPONDING, work.thread.stackTrace))
        }
        val end = awaitEnd(work)
        if (waitsForDisplay) return
        logcat(LogPriority.WARN) {
            val duration = (end.at - work.startedAt).nanoseconds.inWholeMilliseconds.milliseconds
            WindowThreadFrozen(duration, stack).asLog() + "Classes loaded: ${end.classesAfter - work.classesBefore}"
        }
    }

    /** Waits until the work has ended or taken [duration], and tells whether it still goes on. */
    private fun WindowThreadQueue.Work.lasts(duration: Duration): Boolean {
        while (end == null) {
            val left = duration - (System.nanoTime() - startedAt).nanoseconds
            if (!left.isPositive()) return true
            TimeUnit.NANOSECONDS.sleep(minOf(left, CHECK_INTERVAL).inWholeNanoseconds)
        }
        return false
    }

    private fun awaitEnd(work: WindowThreadQueue.Work): WindowThreadQueue.End {
        while (true) {
            work.end?.let { return it }
            TimeUnit.NANOSECONDS.sleep(CHECK_INTERVAL.inWholeNanoseconds)
        }
    }

    private const val SWAP_BUFFERS = "swapBuffers"

    private val NOTICEABLE = 300.milliseconds

    // As long as Android waits on an app's input before it reports the app not responding
    private val NOT_RESPONDING = 5.seconds

    private val CHECK_INTERVAL = 300.milliseconds
}

/** The window thread worked on one event for [duration]; the stack is the thread's while it did. */
private class WindowThreadFrozen(duration: Duration, stack: Array<StackTraceElement>) :
    Throwable("The window thread didn't answer for $duration") {
    init {
        stackTrace = stack
    }
}
