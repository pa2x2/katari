package app.katari.extension.compat.webkit

import android.os.Looper
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.util.concurrent.CompletableFuture
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * What Chromium asks the web views' clients about the loads of their pages. The clients answer on the main looper's
 * thread, and every page waits until they have, so that thread never waits for a page without answering meanwhile.
 */
internal object LoadQuestions {
    private const val ANSWER_SECONDS = 2L

    private val waiting = LinkedBlockingQueue<() -> Unit>()

    /** What [question] answers on the main looper's thread; false where it takes too long to. */
    fun ask(question: () -> Boolean): Boolean {
        val answer = CompletableFuture<Boolean>()
        waiting += {
            try {
                answer.complete(question())
            } finally {
                answer.complete(false)
            }
        }
        onMainLooper {
            while (true) waiting.poll()?.invoke() ?: break
        }
        return try {
            answer.get(ANSWER_SECONDS, TimeUnit.SECONDS)
        } catch (_: TimeoutException) {
            logcat(LogPriority.WARN) { "The web views' clients didn't say in time whether they override a load" }
            false
        }
    }

    /** Runs [block], which waits for a page. */
    fun answerDuring(block: () -> Unit) {
        if (Looper.myLooper() != Looper.getMainLooper()) return block()
        val done = CompletableFuture.runAsync(block)
        val _ = done.whenComplete { _, _ -> waiting += {} }
        while (!done.isDone) waiting.take().invoke()
        done.join()
    }
}
