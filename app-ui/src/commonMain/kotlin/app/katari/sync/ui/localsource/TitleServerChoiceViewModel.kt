package app.katari.sync.ui.localsource

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.metro.AppCoroutineScope
import app.katari.sync.client.kind.localtitle.LocalTitleId
import app.katari.sync.client.localsource.LocalTitleChoice
import app.katari.sync.client.localsource.LocalTitleChoices
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.util.lang.launchIO

/** Where an open entry's title is kept, for its menu; the choices run on when its screen closes. */
@AssistedInject
class TitleServerChoiceViewModel(
    @Assisted entryId: Long,
    private val choices: LocalTitleChoices,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(entryId: Long): TitleServerChoiceViewModel
    }

    val place: StateFlow<LocalTitleChoice?> = choices.placeOf(entryId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    fun keepOnServer(title: LocalTitleId) {
        appScope.launchIO { choices.keepOnServer(title) }
    }

    fun keepHere(title: LocalTitleId) {
        appScope.launchIO { choices.keepHere(title) }
    }

    private companion object {
        const val STOP_TIMEOUT = 5_000L
    }
}
