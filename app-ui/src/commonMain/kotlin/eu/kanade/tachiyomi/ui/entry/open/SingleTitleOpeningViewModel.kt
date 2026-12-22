package eu.kanade.tachiyomi.ui.entry.open

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.entry.interactions.source.EntrySourceRefreshFeature
import app.katari.entry.interactions.source.EntrySourceRefreshRequest
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.model.Entry

/** Asks a title's source for its only chapter, so the title can open. */
@AssistedInject
class SingleTitleOpeningViewModel(
    @Assisted entryId: Long,
    getEntry: GetEntry,
    getTapTarget: GetEntryTapTarget,
    sourceRefreshFeature: EntrySourceRefreshFeature,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(entryId: Long): SingleTitleOpeningViewModel
    }

    val entry: StateFlow<Entry?> =
        getEntry.subscribe(entryId).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** What to open now that the source has answered; null until then. */
    val target: StateFlow<Target?>
        field = MutableStateFlow<Target?>(null)

    init {
        viewModelScope.launchIO {
            val entry = getEntry.await(entryId) ?: return@launchIO
            val _ = sourceRefreshFeature.refresh(EntrySourceRefreshRequest(entry, manual = false))
            val opens = when (val refreshed = getTapTarget.await(entryId)) {
                // The source couldn't say, and the details page says why
                EntryTapTarget.UnfetchedContent -> EntryTapTarget.Details
                else -> refreshed
            }
            target.value = Target(getEntry.await(entryId) ?: entry, opens)
        }
    }

    class Target(val entry: Entry, val opens: EntryTapTarget)
}
