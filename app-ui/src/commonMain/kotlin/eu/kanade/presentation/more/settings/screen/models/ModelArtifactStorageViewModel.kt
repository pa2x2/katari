package eu.kanade.presentation.more.settings.screen.models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.model.artifacts.api.ModelArtifactStore
import app.katari.model.artifacts.api.descriptor.ModelArtifactId
import app.katari.model.artifacts.ui.usage.ModelArtifactUser
import app.katari.model.artifacts.ui.usage.StoredModels
import app.katari.model.artifacts.ui.usage.observeStoredModels
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Stored model revisions sorted by what the features that run models use them for. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class ModelArtifactStorageViewModel(
    private val store: ModelArtifactStore,
    users: Set<ModelArtifactUser>,
) : ViewModel() {
    val stored: StateFlow<StoredModels?> =
        store.observeStoredModels(users).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun delete(artifact: ModelArtifactId) {
        viewModelScope.launch { store.delete(artifact) }
    }

    /** Deletes every model no feature of this build asks for. */
    fun deleteObsolete() {
        val obsolete = stored.value?.obsolete.orEmpty().map { it.descriptor.id }.distinct()
        viewModelScope.launch { obsolete.forEach { store.delete(it) } }
    }
}
