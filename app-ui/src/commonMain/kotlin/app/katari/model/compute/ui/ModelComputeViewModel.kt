package app.katari.model.compute.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.model.engine.compute.ModelComputeDevice
import app.katari.model.engine.compute.ModelComputePolicy
import app.katari.model.engine.compute.ModelComputeStatus
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class ModelComputeViewModel(private val policy: ModelComputePolicy) : ViewModel() {
    // Not eagerly: resolving Automatic runs the GPU check, which only a shown status needs
    val status: StateFlow<ModelComputeStatus?> =
        policy.status.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    fun choose(choice: ModelComputeDevice) = policy.choose(choice)

    suspend fun takeCrashFallback(): Boolean = policy.takeCrashFallback()
}
