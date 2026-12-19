package eu.kanade.tachiyomi.ui.browse.immersive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.media.EntryImmersiveAvailability
import app.katari.entry.interactions.media.EntryImmersiveChildRefreshResult
import app.katari.entry.interactions.media.EntryImmersiveChildRequirement
import app.katari.entry.interactions.media.EntryImmersiveContext
import app.katari.entry.interactions.media.EntryImmersiveFeature
import app.katari.entry.interactions.media.EntryImmersiveHandle
import app.katari.entry.interactions.media.EntryImmersiveLoadRequest
import app.katari.entry.interactions.media.EntryImmersiveLoadResult
import app.katari.entry.interactions.media.EntryImmersiveUnavailableReason
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.source.service.SourceManager
import java.util.concurrent.ConcurrentHashMap

@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class EntryImmersiveViewModel(
    private val entryChapterRepository: EntryChapterRepository,
    private val immersiveFeature: EntryImmersiveFeature,
    private val sourceManager: SourceManager,
) : ViewModel() {

    val state: StateFlow<EntryImmersiveViewModel.State>
        field = MutableStateFlow<EntryImmersiveViewModel.State>(State())

    private val loadJobs = ConcurrentHashMap<EntryImmersiveItemKey, Job>()
    private val loadTokens = ConcurrentHashMap<EntryImmersiveItemKey, Any>()

    fun load(context: PlatformContext, item: EntryImmersiveItem, force: Boolean = false) {
        val entry = item.entry
        val ref = item.key
        val existing = state.value.items[ref]
        if (!force && (existing is ItemState.Loading || existing is ItemState.Ready)) return

        loadJobs.remove(ref)?.cancel()
        release(existing)

        val token = Any()
        loadTokens[ref] = token
        state.update { current ->
            current.copy(items = current.items + (ref to ItemState.Loading(entry)))
        }

        val job = viewModelScope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
            try {
                val nextState = resolveItem(context, item, forceSync = force)
                val accepted = synchronized(loadTokens) {
                    if (loadTokens[ref] !== token) {
                        false
                    } else {
                        state.update { current ->
                            current.copy(items = current.items + (ref to nextState))
                        }
                        true
                    }
                }
                if (!accepted) release(nextState)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                synchronized(loadTokens) {
                    if (loadTokens[ref] === token) {
                        state.update { current ->
                            current.copy(items = current.items + (ref to ItemState.Error(entry, e)))
                        }
                    }
                }
            } finally {
                synchronized(loadTokens) {
                    if (loadTokens[ref] === token) {
                        loadTokens.remove(ref)
                        loadJobs.remove(ref)
                    }
                }
            }
        }
        loadJobs[ref] = job
        job.start()
    }

    fun retain(itemRefs: Set<EntryImmersiveItemKey>) {
        val evictedRefs = (loadJobs.keys + state.value.items.keys).filterNot(itemRefs::contains).toSet()
        if (evictedRefs.isEmpty()) return

        val releasedStates = synchronized(loadTokens) {
            evictedRefs.forEach { ref ->
                loadJobs.remove(ref)?.cancel()
                loadTokens.remove(ref)
            }
            val states = evictedRefs.mapNotNull(state.value.items::get)
            state.update { current ->
                current.copy(items = current.items.filterKeys { it in itemRefs })
            }
            states
        }
        releasedStates.forEach(::release)
    }

    fun retry(context: PlatformContext, item: EntryImmersiveItem) {
        load(context, item, force = true)
    }

    fun renderer(handle: EntryImmersiveHandle) = immersiveFeature.renderer(handle)

    override fun onCleared() {
        loadJobs.values.forEach(Job::cancel)
        loadJobs.clear()
        loadTokens.clear()
        state.value.items.values.forEach(::release)
        super.onCleared()
    }

    private suspend fun resolveItem(context: PlatformContext, item: EntryImmersiveItem, forceSync: Boolean): ItemState {
        val entry = item.entry
        val source = sourceManager.get(entry.source)
        val availability = when (
            val result = immersiveFeature.availability(EntryImmersiveContext(entry, source))
        ) {
            is EntryImmersiveAvailability.Available -> result
            is EntryImmersiveAvailability.ContextuallyUnavailable ->
                return ItemState.Unavailable(entry, result.reason)
            is EntryImmersiveAvailability.Inapplicable -> return ItemState.Inapplicable(entry)
        }

        val chapters = when (availability.childRequirement) {
            EntryImmersiveChildRequirement.NONE -> emptyList()
            EntryImmersiveChildRequirement.FIRST_READING_CHILD -> item.chapter?.let(::listOf) ?: run {
                var current = entryChapterRepository.getChaptersByEntryIdAwait(entry.id)
                if (forceSync || current.isEmpty()) {
                    when (val refresh = immersiveFeature.refreshChildren(entry)) {
                        EntryImmersiveChildRefreshResult.Refreshed -> Unit
                        is EntryImmersiveChildRefreshResult.ContextuallyUnavailable -> {
                            return ItemState.Unavailable(entry, refresh.reason)
                        }
                        is EntryImmersiveChildRefreshResult.Inapplicable -> return ItemState.Inapplicable(entry)
                        is EntryImmersiveChildRefreshResult.Failed -> return ItemState.Error(entry, refresh.error)
                    }
                    current = entryChapterRepository.getChaptersByEntryIdAwait(entry.id)
                }
                current
            }
        }

        return when (
            val result = immersiveFeature.load(
                EntryImmersiveLoadRequest(
                    context = context,
                    entry = entry,
                    source = source,
                    children = chapters,
                    child = item.chapter,
                ),
            )
        ) {
            is EntryImmersiveLoadResult.Loaded -> ItemState.Ready(entry, result.child, result.handle)
            is EntryImmersiveLoadResult.ContextuallyUnavailable -> ItemState.Unavailable(entry, result.reason)
            is EntryImmersiveLoadResult.Inapplicable -> ItemState.Inapplicable(entry)
            is EntryImmersiveLoadResult.Failed -> ItemState.Error(entry, result.error)
        }
    }

    private fun release(state: ItemState?) {
        val ready = state as? ItemState.Ready ?: return
        immersiveFeature.release(ready.handle)
    }

    data class State(
        val items: Map<EntryImmersiveItemKey, ItemState> = emptyMap(),
    )

    sealed interface ItemState {
        val entry: Entry

        data class Loading(override val entry: Entry) : ItemState

        data class Ready(
            override val entry: Entry,
            val chapter: EntryChapter?,
            val handle: EntryImmersiveHandle,
        ) : ItemState

        data class Inapplicable(override val entry: Entry) : ItemState

        data class Unavailable(
            override val entry: Entry,
            val reason: EntryImmersiveUnavailableReason,
        ) : ItemState

        data class Error(
            override val entry: Entry,
            val throwable: Throwable,
        ) : ItemState
    }
}

/**
 * What one immersive page shows: [entry], or with [chapter] that chapter of it, such as a feed release's, which the page
 * shows whether or not it is the first to read. [key] tells the page's item apart from others of the same entry.
 */
data class EntryImmersiveItem(
    val entry: Entry,
    val chapter: EntryChapter? = null,
    val key: EntryImmersiveItemKey = entry.immersiveItemKey(),
)

/** An immersive page's item: an entry, or with [release] one of its releases, such as a feed item's key. */
data class EntryImmersiveItemKey(
    val id: Long,
    val type: EntryType,
    val release: String? = null,
)

fun Entry.immersiveItemKey(): EntryImmersiveItemKey {
    return EntryImmersiveItemKey(id = id, type = type)
}

fun entryImmersiveItemKey(key: EntryImmersiveItemKey): String {
    return listOfNotNull(key.type.name, key.id.toString(), key.release).joinToString(":")
}
