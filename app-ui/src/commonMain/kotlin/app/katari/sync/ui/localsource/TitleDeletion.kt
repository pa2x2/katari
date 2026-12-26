package app.katari.sync.ui.localsource

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.katari.core.metro.AppCoroutineScope
import app.katari.sync.client.kind.localtitle.LocalTitleId
import app.katari.sync.client.localsource.LocalTitleDeletion
import app.katari.sync.client.localsource.LocalTitleLoss
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.source.local.server.LocalTitleKey
import tachiyomi.source.local.server.LocalTitlePlaces

/**
 * Asks whether to delete the title of the entry [entryId] from the server, and does it; null while the server doesn't
 * have it. [onGone] runs once it was deleted where that leaves nothing of it on this device.
 */
@Composable
internal fun rememberTitleDeletion(entryId: Long, onGone: () -> Unit): (() -> Unit)? {
    val model = assistedMetroViewModel<TitleDeletionViewModel, TitleDeletionViewModel.Factory>(
        key = "sync-title-deletion-$entryId",
    ) { create(entryId) }
    val deletion by model.deletion.collectAsStateWithLifecycle()
    var asking by rememberSaveable { mutableStateOf(false) }
    val shown = deletion ?: return null
    if (asking) {
        DeleteFromServerDialog(
            title = shown.name,
            loss = shown.loss,
            onDelete = { ownFilesToo ->
                asking = false
                model.delete(shown.title, ownFilesToo)
                if (ownFilesToo || !model.hasOwnFiles(shown.title)) onGone()
            },
            onDismissRequest = { asking = false },
        )
    }
    return { asking = true }
}

/** What an open entry's title loses once it is deleted from the server; the deletion runs on when its screen closes. */
@AssistedInject
class TitleDeletionViewModel(
    @Assisted entryId: Long,
    entries: EntryRepository,
    private val places: LocalTitlePlaces,
    private val titleDeletion: LocalTitleDeletion,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(entryId: Long): TitleDeletionViewModel
    }

    internal class Deletion(val title: LocalTitleKey, val name: String, val loss: LocalTitleLoss)

    /** Null while the server doesn't have the title. */
    @OptIn(ExperimentalCoroutinesApi::class)
    internal val deletion: StateFlow<Deletion?> = combine(
        entries.getEntryByIdAsFlow(entryId),
        places.changes,
    ) { entry, onServer ->
        val title = LocalTitleKey(entry.type, entry.url)
        (title to entry.displayTitle).takeIf { entry.source == LOCAL_SOURCE_ID && title in onServer }
    }
        .distinctUntilChanged()
        .flatMapLatest { named ->
            val (title, name) = named ?: return@flatMapLatest flowOf(null)
            titleDeletion.lossOf(LocalTitleId(title)).map { Deletion(title, name, it) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    fun hasOwnFiles(title: LocalTitleKey): Boolean = places.hasOwnFiles(title)

    fun delete(title: LocalTitleKey, ownFilesToo: Boolean) {
        appScope.launchIO { titleDeletion.delete(LocalTitleId(title), ownFilesToo) }
    }

    private companion object {
        const val STOP_TIMEOUT = 5_000L
    }
}
