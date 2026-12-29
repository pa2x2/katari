package app.katari.desktop.window

import java.awt.AWTEvent
import java.awt.EventQueue
import java.awt.Toolkit
import java.lang.management.ManagementFactory
import java.util.concurrent.locks.LockSupport

/**
 * The event queue of the app's windows, one for the whole process, as a queue put over another takes all of its events.
 * [asComposeExpects] corrects each event before any window sees it, or drops it with null. The queue also tells what
 * the window thread is doing ([awaitWork]), which [WindowThreadFreezes] watches.
 */
internal class WindowThreadQueue private constructor(
    private val asComposeExpects: (AWTEvent) -> AWTEvent?,
) : EventQueue() {
    private val classLoading = ManagementFactory.getClassLoadingMXBean()

    /** The event the window thread is working on; null while it waits for one. */
    @Volatile
    var work: Work? = null
        private set

    @Volatile
    private var idleWatcher: Thread? = null

    class Work(val thread: Thread, val startedAt: Long, val classesBefore: Long) {
        /** Null while the work goes on. */
        @Volatile
        var end: End? = null
    }

    class End(val at: Long, val classesAfter: Long)

    override fun dispatchEvent(event: AWTEvent) {
        val corrected = asComposeExpects(event) ?: return
        // An event that opened a modal dialog runs this one from the dialog's own event loop, so the window answers again
        this.work?.finish()
        val work = Work(Thread.currentThread(), System.nanoTime(), classLoading.totalLoadedClassCount)
        this.work = work
        idleWatcher?.let(LockSupport::unpark)
        try {
            super.dispatchEvent(corrected)
        } finally {
            this.work = null
            work.finish()
        }
    }

    private fun Work.finish() {
        if (end == null) end = End(System.nanoTime(), classLoading.totalLoadedClassCount)
    }

    /** What the window thread works on, waiting while it has nothing to do. Only one thread may call it. */
    fun awaitWork(): Work {
        while (true) {
            work?.let { return it }
            idleWatcher = Thread.currentThread()
            try {
                if (work == null) LockSupport.park(this)
            } finally {
                idleWatcher = null
            }
            if (Thread.interrupted()) throw InterruptedException()
        }
    }

    companion object {
        @Volatile
        var installed: WindowThreadQueue? = null
            private set

        /** Starts the toolkit, so it runs only once the window toolkit is chosen. */
        fun install(asComposeExpects: (AWTEvent) -> AWTEvent?) {
            val queue = WindowThreadQueue(asComposeExpects)
            Toolkit.getDefaultToolkit().systemEventQueue.push(queue)
            installed = queue
        }
    }
}
