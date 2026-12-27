package eu.kanade.tachiyomi.ui.download

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.entry.interactions.download.EntryDownloadHold
import app.katari.entry.interactions.download.EntryDownloadQueueGroup
import app.katari.entry.interactions.download.EntryDownloadQueueItem
import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import app.katari.entry.interactions.download.EntryDownloadRuntimeState
import app.katari.profiles.core.Profile
import app.katari.profiles.core.ProfileManager
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.ui.queues.QueueMainAction
import eu.kanade.tachiyomi.ui.queues.QueuesState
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
        val items = runtime.queue.flatMap(EntryDownloadQueueGroup::items)
        val groups = runtime.queue
            .map { group -> group.copy(items = group.items.filter { it.profileId == profileManager.activeProfileId }) }
            .filter { it.items.isNotEmpty() }
        DownloadQueueState(
            groups = groups,
            others = profiles.filter { it.id != profileManager.activeProfileId }.mapNotNull { profile ->
                items.filter { it.profileId == profile.id }
                    .takeIf { it.isNotEmpty() }
                    ?.let { theirs ->
                        val failed = theirs.count { it.isFailed }
                        OtherProfileDownloads(
                            profile = profile,
                            isLocked = profileManager.isLockedAway(profile.id),
                            queue = QueuesState(pending = theirs.size - failed, failed = failed),
                        )
                    }
            },
            hold = runtime.hold,
            // The profiles share one queue, which pauses as a whole
            mainAction = when {
                items.any { !it.isFailed } ->
                    if (runtime.isRequested) QueueMainAction.Pause else QueueMainAction.Resume
                groups.isNotEmpty() -> QueueMainAction.RetryAll
                else -> null
            },
        )
    }
        .onEach { queue -> arranged.update { order -> order?.takeUnless { it.isMetBy(queue.groups) } } }

    val state: StateFlow<DownloadQueueState> = combine(queue, arranged) { queue, order ->
        order?.let { queue.copy(groups = it.applyTo(queue.groups)) } ?: queue
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), DownloadQueueState())

    fun run(action: QueueMainAction) = when (action) {
        QueueMainAction.Pause -> downloadRuntime.pause()
        QueueMainAction.Resume -> downloadRuntime.start()
        QueueMainAction.RetryAll -> retryFailed()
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
        downloadRuntime.reorderEntry(item.entryType, item.sourceId, item.entryId, moveToTop)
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
 * The download queue as the open profile sees it.
 *
 * @property groups its own downloads, by source.
 * @property others how much other profiles have in the queue.
 * @property hold what keeps downloads waiting, though maybe not all of them.
 * @property mainAction null while the open profile can do nothing about what is left.
 */
@Immutable
data class DownloadQueueState(
    val groups: List<EntryDownloadQueueGroup> = emptyList(),
    val others: List<OtherProfileDownloads> = emptyList(),
    val hold: EntryDownloadHold? = null,
    val mainAction: QueueMainAction? = null,
) {
    val isEmpty: Boolean
        get() = groups.isEmpty() && others.isEmpty()

    val count: Int
        get() = groups.sumOf { it.items.size }

    val failed: List<EntryDownloadQueueItem>
        get() = groups.flatMap { it.items }.filter { it.isFailed }
}

/** How much another profile has in the queue, which is all the open one sees of it. */
@Immutable
data class OtherProfileDownloads(val profile: Profile, val isLocked: Boolean, val queue: QueuesState)
