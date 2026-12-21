package tachiyomi.core.common.util.lang

import kotlinx.coroutines.channels.getOrElse
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingCommand
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.produceIn
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration

/**
 * Keeps a view model's flows running while its screen is hidden, but holds back database and other frequent
 * updates until the screen is visible again, so returning to it shows the last state instead of re-running
 * everything. Flows collected without a gate in their context are unaffected.
 */
class SubscriberGate : AbstractCoroutineContextElement(SubscriberGate) {

    companion object Key : CoroutineContext.Key<SubscriberGate>

    private val open = MutableStateFlow(true)

    fun whileSubscribed(stopTimeout: Duration): SharingStarted = object : SharingStarted {
        override fun command(subscriptionCount: StateFlow<Int>): Flow<SharingCommand> = flow {
            emit(SharingCommand.START)
            subscriptionCount
                .map { it > 0 }
                .distinctUntilChanged()
                .collectLatest { subscribed ->
                    if (!subscribed) delay(stopTimeout)
                    open.value = subscribed
                }
        }
    }

    internal suspend fun awaitOpen() {
        open.first { it }
    }
}

fun <T> Flow<T>.pausedWhileUnsubscribed(): Flow<T> = flow {
    val gate = currentCoroutineContext()[SubscriberGate]
    if (gate == null) {
        emitAll(this@pausedWhileUnsubscribed)
        return@flow
    }
    coroutineScope {
        val updates = this@pausedWhileUnsubscribed.conflate().produceIn(this)
        for (update in updates) {
            gate.awaitOpen()
            // An update that came while the screen was hidden supersedes the one taken before: sending both would run
            // the screen's query twice when it returns
            emit(updates.tryReceive().getOrElse { update })
        }
    }
}
