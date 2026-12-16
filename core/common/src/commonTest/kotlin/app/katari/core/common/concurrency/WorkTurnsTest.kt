package app.katari.core.common.concurrency

import io.kotest.matchers.collections.shouldContainExactly
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WorkTurnsTest {

    @Test
    fun `the page on screen runs before waiting background work, even when a page handed the turn was dropped`() =
        runTest {
            val turns = WorkTurns()
            val order = mutableListOf<String>()
            val running = CompletableDeferred<Unit>()
            lateinit var scrolledAway: Job
            launch {
                turns.withTurn({ false }) {
                    running.await()
                    order += "running"
                }
                // The next waiter already holds the turn but has not resumed yet.
                scrolledAway.cancel()
            }
            runCurrent()
            launch { turns.withTurn({ false }) { order += "background" } }
            runCurrent()
            scrolledAway = launch { turns.withTurn({ true }) { order += "scrolled away" } }
            launch { turns.withTurn({ true }) { order += "on screen" } }
            runCurrent()

            running.complete(Unit)
            runCurrent()

            order shouldContainExactly listOf("running", "on screen", "background")
        }

    @Test
    fun `a page turned to while it waits goes ahead of the pages that asked before it`() = runTest {
        val turns = WorkTurns()
        val order = mutableListOf<String>()
        val running = CompletableDeferred<Unit>()
        val shown = mutableSetOf("current")
        launch { turns.withTurn({ "current" in shown }) { running.await() } }
        runCurrent()
        listOf("previous", "next").forEach { page ->
            launch { turns.withTurn({ page in shown }) { order += page } }
        }
        runCurrent()

        shown.clear()
        shown += "next"
        running.complete(Unit)
        runCurrent()

        order shouldContainExactly listOf("next", "previous")
    }

    @Test
    fun `work off screen hands its turn to a page on screen between parts and gets it back before earlier waiters`() =
        runTest {
            val turns = WorkTurns()
            val order = mutableListOf<String>()
            val firstPartDone = CompletableDeferred<Unit>()
            launch {
                turns.withTurn({ false }) {
                    firstPartDone.await()
                    yieldToScreen()
                    order += "neighbour"
                }
            }
            runCurrent()
            launch { turns.withTurn({ false }) { order += "background" } }
            launch { turns.withTurn({ true }) { order += "on screen" } }
            runCurrent()

            firstPartDone.complete(Unit)
            runCurrent()

            order shouldContainExactly listOf("on screen", "neighbour", "background")
        }

    @Test
    fun `work cancelled while it waits to resume leaves the turn with the page on screen`() = runTest {
        val turns = WorkTurns()
        val order = mutableListOf<String>()
        val onScreenRunning = CompletableDeferred<Unit>()
        val onScreenWaits = CompletableDeferred<Unit>()
        val neighbour = launch {
            turns.withTurn({ false }) {
                onScreenWaits.await()
                yieldToScreen()
            }
        }
        runCurrent()
        launch {
            turns.withTurn({ true }) {
                onScreenRunning.await()
                order += "on screen"
            }
        }
        runCurrent()
        onScreenWaits.complete(Unit)
        runCurrent()
        // The neighbour already handed its turn on and waits to resume when it leaves
        neighbour.cancel()
        runCurrent()
        launch { turns.withTurn({ false }) { order += "next" } }
        runCurrent()

        order shouldContainExactly emptyList()
        onScreenRunning.complete(Unit)
        runCurrent()
        order shouldContainExactly listOf("on screen", "next")
    }
}
