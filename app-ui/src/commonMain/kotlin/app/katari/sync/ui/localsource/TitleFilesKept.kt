package app.katari.sync.ui.localsource

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.katari.core.metro.AppCoroutineScope
import app.katari.sync.client.kind.localtitle.LocalTitleId
import app.katari.sync.client.localsource.keep.LocalTitleKeeping
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.source.local.server.KeptBy
import tachiyomi.source.local.server.LocalTitleKey
import tachiyomi.source.local.server.LocalTitlePlaces

/** Whether a title of the local source keeps all its files on this device, and the switch between the two. */
class TitleFilesKept(val keepsFiles: Boolean, val onChange: (Boolean) -> Unit)

/**
 * The choice for the entry [entryId]; null where there is none to make: the person put all its files here themselves,
 * the server has none, or the device keeps every title's.
 */
@Composable
fun rememberTitleFilesKept(entryId: Long): TitleFilesKept? {
    val model = assistedMetroViewModel<TitleFilesKeptViewModel, TitleFilesKeptViewModel.Factory>(
        key = "sync-title-files-kept-$entryId",
    ) { create(entryId) }
    val keepsFiles by model.keepsFiles.collectAsStateWithLifecycle()
    return remember(model, keepsFiles) { keepsFiles?.let { TitleFilesKept(it, model::keepFiles) } }
}

/** Whether an open entry's title keeps its files here, for its menu; the choice runs on when its screen closes. */
@AssistedInject
class TitleFilesKeptViewModel(
    @Assisted entryId: Long,
    entries: EntryRepository,
    places: LocalTitlePlaces,
    private val keeping: LocalTitleKeeping,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(entryId: Long): TitleFilesKeptViewModel
    }

    private var title: LocalTitleKey? = null

    /** Null where there is no choice. */
    val keepsFiles: StateFlow<Boolean?> = combine(entries.getEntryByIdAsFlow(entryId), places.changes) {
            entry,
            titles,
        ->
        if (entry.source != LOCAL_SOURCE_ID) return@combine null
        title = LocalTitleKey(entry.type, entry.url)
        titles[title]?.takeIf { it.hasFilesOfOthers && it.keptBy != KeptBy.DEVICE }?.let { it.keptBy != null }
    }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    fun keepFiles(keeps: Boolean) {
        val title = title ?: return
        appScope.launchIO { keeping.keep(LocalTitleId(title), keeps) }
    }

    private companion object {
        const val STOP_TIMEOUT = 5_000L
    }
}
