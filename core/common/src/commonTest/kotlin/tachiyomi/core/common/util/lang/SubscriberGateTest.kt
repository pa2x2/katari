package tachiyomi.core.common.util.lang

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.time.Duration

class SubscriberGateTest {

    @Test
    fun `changes made while the screen is hidden reach it once, as the newest, when it returns`() = runTest {
        val gate = SubscriberGate()
        val subscribers = MutableStateFlow(1)
        backgroundScope.launch { gate.whileSubscribed(Duration.ZERO).command(subscribers).collect() }
        val changes = MutableSharedFlow<Int>()
        val received = mutableListOf<Int>()
        backgroundScope.launch(gate) { changes.pausedWhileUnsubscribed().collect { received += it } }
        runCurrent()

        changes.emit(1)
        runCurrent()
        subscribers.value = 0
        runCurrent()
        changes.emit(2)
        changes.emit(3)
        changes.emit(4)
        runCurrent()
        received shouldBe listOf(1)

        subscribers.value = 1
        runCurrent()
        received shouldBe listOf(1, 4)
    }
}
