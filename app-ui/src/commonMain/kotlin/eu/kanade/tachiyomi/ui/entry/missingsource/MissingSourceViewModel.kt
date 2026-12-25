package eu.kanade.tachiyomi.ui.entry.missingsource

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.tachiyomi.extension.ExtensionManagement
import eu.kanade.tachiyomi.extension.missing.MissingSourceCause
import eu.kanade.tachiyomi.extension.missing.MissingSources
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.util.lang.launchIO
import kotlin.time.Duration.Companion.seconds

/**
 * Finds why a source is missing and what brings it back, trusting its installed extension or installing one a store
 * lists: an entry's from a sheet it opens and closes, a feed's from its row in Manage feeds.
 */
@AssistedInject
class MissingSourceViewModel(
    @Assisted sourceId: Long,
    private val extensions: ExtensionManagement,
    missingSources: MissingSources,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(sourceId: Long): MissingSourceViewModel
    }

    private val source = missingSources.of(sourceId)

    private val _sheetShown = MutableStateFlow(false)
    val sheetShown: StateFlow<Boolean> = _sheetShown.asStateFlow()

    /** Null until it's known. */
    val cause: StateFlow<MissingSourceCause?> = source.cause.whileShown(null)

    val listing: StateFlow<Extension.Available?> = source.listing.whileShown(null)

    val installStep: StateFlow<InstallStep> = source.installStep.whileShown(InstallStep.Idle)

    /** False where extensions can't be installed; entries then don't offer their missing-source sheet. */
    val isOffered: Boolean
        get() = extensions.isInstallOffered

    fun showSheet() {
        _sheetShown.value = true
    }

    fun dismissSheet() {
        _sheetShown.value = false
    }

    fun trust(extension: Extension.NotLoaded) {
        source.trust(extension)
        dismissSheet()
    }

    fun install(listing: Extension.Available) {
        viewModelScope.launchIO {
            // Once installed the source is no longer missing, which leaves nothing for the sheet to offer
            if (source.install(listing) == InstallStep.Installed) dismissSheet()
        }
    }

    private fun <T> Flow<T>.whileShown(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), initial)
}
