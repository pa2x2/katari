package eu.kanade.tachiyomi.ui.download

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.entry.interactions.download.EntryDownloadQueueGroup
import app.katari.entry.interactions.download.EntryDownloadQueueItem
import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import app.katari.entry.interactions.download.EntryDownloadRuntimeState
import app.katari.entry.interactions.download.EntryDownloadWait
import app.katari.profiles.core.ProfileManager
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class DownloadQueueViewModel(
    private val downloadRuntime: EntryDownloadRuntimeFeature,
    private val profileManager: ProfileManager,
    val failureMessages: DownloadFailureMessages,
) : ViewModel() {

    // The order a drag arranged, shown before the queue reports it so rows don't jump back in between.
    private val arranged = MutableStateFlow<DownloadQueueOrder?>(null)

    // The whole queue, other profiles' downloads included
    private val runtime: StateFlow<EntryDownloadRuntimeState> = downloadRuntime.state
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), EntryDownloadRuntimeState())

    private val queue = combine(runtime, profileManager.activeProfile, profileManager.profiles) {
            runtime,
            _,
            profiles,
        ->
        val (locked, open) = runtime.queue.flatMap(EntryDownloadQueueGroup::items)
            .partition { profileManager.isLockedAway(it.profileId) }
        DownloadQueueState(
            groups = if (locked.isEmpty()) {
                runtime.queue
            } else {
                val shown = open.toSet()
                runtime.queue.map { group -> group.copy(items = group.items.filter { it in shown }) }
                    .filter { it.items.isNotEmpty() }
            },
            locked = profiles.mapNotNull { profile ->
                locked.count { it.profileId == profile.id }
                    .takeIf { it > 0 }
                    ?.let { LockedProfileDownloads(profile.id, profile.name, it) }
            },
            waitingFor = runtime.waitingFor,
            mainAction = when {
                (open + locked).any { !it.isFailed } ->
                    if (runtime.isRequested) DownloadQueueMainAction.Pause else DownloadQueueMainAction.Resume
                open.isNotEmpty() -> DownloadQueueMainAction.RetryAll
                else -> null
            },
        )
    }
        .onEach { queue -> arranged.update { order -> order?.takeUnless { it.isMetBy(queue.groups) } } }

    val state: StateFlow<DownloadQueueState> = combine(queue, arranged) { queue, order ->
        order?.let { queue.copy(groups = it.applyTo(queue.groups)) } ?: queue
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), DownloadQueueState())

    fun run(action: DownloadQueueMainAction) = when (action) {
        DownloadQueueMainAction.Pause -> downloadRuntime.pause()
        DownloadQueueMainAction.Resume -> downloadRuntime.start()
        DownloadQueueMainAction.RetryAll -> retryFailed()
    }

    fun allowAnyNetwork() {
        downloadRuntime.allowAnyNetworkForQueue()
    }

    fun cancelAll() {
        viewModelScope.launch { downloadRuntime.cancelAllFor(profileManager) }
    }

    fun retryFailed() {
        downloadRuntime.retry(state.value.failed)
    }

    fun removeFailed() {
        downloadRuntime.cancelQueued(state.value.failed)
    }

    /** Moves the row or source with key [from] to where [to] is, which [submitArrangement] makes the queue's order. */
    fun arrange(from: String, to: String) {
        arranged.update { order -> (order ?: DownloadQueueOrder.of(state.value.groups)).moved(from, to) ?: order }
    }

    /** Submits the arranged order once a drag is released, or at once after a move by the keyboard or a menu. */
    fun submitArrangement() {
        // The state takes on a new order only later
        arranged.value?.let { order -> reorder(order.applyTo(state.value.groups).flatMap { it.items }) }
    }

    fun <R : Comparable<R>> sort(selector: (EntryDownloadQueueItem) -> R, reverse: Boolean) {
        val items = state.value.groups.sortedWithinGroups(selector, reverse)
        arranged.value = null
        reorder(items)
    }

    fun moveItem(item: EntryDownloadQueueItem, moveToTop: Boolean) {
        val items = state.value.groups.withItemMoved(item, moveToTop)
        arranged.value = null
        reorder(items)
    }

    fun moveSeries(item: EntryDownloadQueueItem, moveToTop: Boolean) {
        arranged.value = null
        downloadRuntime.reorderEntry(item.entryType, item.entryId, moveToTop)
    }

    fun retry(item: EntryDownloadQueueItem) {
        downloadRuntime.retry(listOf(item))
    }

    fun cancel(item: EntryDownloadQueueItem) {
        downloadRuntime.cancelQueued(listOf(item))
    }

    fun cancelSeries(item: EntryDownloadQueueItem) {
        val downloads = state.value.groups
            .flatMap { it.items }
            .filter { it.entryType == item.entryType && it.entryId == item.entryId }
        if (downloads.isNotEmpty()) {
            downloadRuntime.cancelQueued(downloads)
        }
    }

    private fun reorder(shown: List<EntryDownloadQueueItem>) {
        downloadRuntime.reorderQueue(runtime.value.queue.flatMap { it.items }.withReordered(shown))
    }
}

/**
 * The download queue as the open profile may see it.
 *
 * @property groups the downloads it may see, by source.
 * @property locked what other profiles have queued that are locked.
 */
@Immutable
data class DownloadQueueState(
    val groups: List<EntryDownloadQueueGroup> = emptyList(),
    val locked: List<LockedProfileDownloads> = emptyList(),
    val waitingFor: EntryDownloadWait? = null,
    val mainAction: DownloadQueueMainAction? = null,
) {
    val count: Int
        get() = groups.sumOf { it.items.size } + locked.sumOf { it.count }

    val failed: List<EntryDownloadQueueItem>
        get() = groups.flatMap { it.items }.filter { it.isFailed }
}

/** How many downloads a locked profile has in the queue, which is all another profile sees of them. */
@Immutable
data class LockedProfileDownloads(val profileId: Long, val name: String, val count: Int)

/** What the queue's button does; there is none while the open profile can do nothing about what is left. */
enum class DownloadQueueMainAction { Pause, Resume, RetryAll }
