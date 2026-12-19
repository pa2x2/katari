package app.katari.entry.interactions.manga.reader.image.render

import io.kotest.matchers.collections.shouldContainExactly
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class WholeDecodeQueueTest {

    @Test
    fun `a freed slot goes to the page most urgent by then and never to a caller that left`() = runTest {
        val queue = WholeDecodeQueue(slots = 1, bytes = 100)
        val started = mutableListOf<String>()
        val running = CompletableDeferred<Unit>()
        fun decode(name: String, urgency: () -> Int, until: CompletableDeferred<Unit>? = null) = async {
            queue.run(bytes = 10, urgency = urgency) {
                started += name
                until?.await()
            }
        }

        val onScreen = decode("on screen", { 0 }, until = running)
        runCurrent()
        // Asked first and nearest, but scrolled past while it waits
        var passedUrgency = 0
        val passed = decode("passed", { passedUrgency })
        val ahead = decode("ahead", { 1 })
        val left = decode("left", { 0 })
        runCurrent()
        passedUrgency = 5
        left.cancel()
        running.complete(Unit)
        joinAll(onScreen, passed, ahead)

        started.shouldContainExactly("on screen", "ahead", "passed")
    }
}
