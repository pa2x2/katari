package app.katari.entry.interactions.chapterwork.work

import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.platform.power.PowerSource
import app.katari.entry.interactions.chapterwork.EntryChapterWorkHandler
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.chapterwork.EntryChapterWorkWaiting
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.entry.model.QueuedChapterWork
import tachiyomi.domain.entry.repository.EntryChapterWorkQueueRepository

/**
 * Whether each kind may work now under its own pause, charging and Wi-Fi rules, or what it waits for. A missing network
 * or Wi-Fi holds a kind while any of its queued chapters would send data over the network.
 */
internal class EntryChapterWorkConditions(
    power: PowerSource,
    network: NetworkConnectivity,
    handlers: Set<EntryChapterWorkHandler>,
    repository: EntryChapterWorkQueueRepository,
) {
    private val states: Flow<Map<EntryChapterWorkKind, State>> = if (handlers.isEmpty()) {
        flowOf(emptyMap())
    } else {
        val pluggedIn = power.isPluggedIn()
        val connected = network.state().distinctUntilChanged()
        val queue = repository.subscribeAll()
        combine(
            handlers.map { handler ->
                val preferences = handler.preferences
                combine(
                    pluggedIn,
                    connected,
                    preferences.onlyWhileCharging.values(),
                    preferences.onlyOverWifi?.values() ?: flowOf(false),
                    combine(preferences.queuePaused.values(), queue.map { handler.needsNetwork(it) }, ::Pair),
                ) { pluggedIn, network, onlyWhileCharging, onlyOverWifi, (paused, needsNetwork) ->
                    val waiting = when {
                        onlyWhileCharging && !pluggedIn -> EntryChapterWorkWaiting.Charger
                        !needsNetwork -> null
                        onlyOverWifi && !network.countsAsWifi -> EntryChapterWorkWaiting.Wifi
                        !network.hasNetwork -> EntryChapterWorkWaiting.Network
                        else -> null
                    }
                    handler.kind to State(paused, waiting)
                }
            },
        ) { it.toMap() }.distinctUntilChanged()
    }

    fun waiting(kind: EntryChapterWorkKind): Flow<EntryChapterWorkWaiting?> =
        states.map { it[kind]?.waiting }.distinctUntilChanged()

    fun paused(kind: EntryChapterWorkKind): Flow<Boolean> = states.map {
        it[kind]?.paused == true
    }.distinctUntilChanged()

    val pausedKinds: Flow<Set<EntryChapterWorkKind>> =
        states.map { all -> all.filterValues { it.paused }.keys }.distinctUntilChanged()

    /** The kinds that may work now: neither paused nor held by their rules. */
    val runnable: Flow<Set<EntryChapterWorkKind>> =
        states.map { all -> all.filterValues { !it.paused && it.waiting == null }.keys }.distinctUntilChanged()

    /** What each held kind waits for. */
    val holds: Flow<Map<EntryChapterWorkKind, EntryChapterWorkWaiting>> = states
        .map { all -> all.mapNotNull { (kind, state) -> state.waiting?.let { kind to it } }.toMap() }
        .distinctUntilChanged()

    private suspend fun EntryChapterWorkHandler.needsNetwork(items: List<QueuedChapterWork>): Boolean = items
        .filter { it.kind == kind.id && it.state == QueuedChapterWork.State.Queued }
        .any { item -> item.setup?.let { usesNetwork(it) } == true }

    private data class State(val paused: Boolean, val waiting: EntryChapterWorkWaiting?)
}

private fun <T> Preference<T>.values(): Flow<T> = changes().onStart { emit(get()) }.distinctUntilChanged()
