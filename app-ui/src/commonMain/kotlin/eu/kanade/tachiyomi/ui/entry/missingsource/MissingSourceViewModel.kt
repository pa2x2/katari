package eu.kanade.tachiyomi.ui.entry.missingsource

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.missingextensions.model.cantInstall
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.tachiyomi.extension.ExtensionManagement
import eu.kanade.tachiyomi.extension.kind.ExtensionCompatibility
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.takeWhile
import tachiyomi.core.common.util.lang.launchIO
import kotlin.time.Duration.Companion.seconds

/**
 * Finds a store listing that provides a missing source and installs it: an entry's from a sheet it opens and closes, a
 * feed's from its row in Manage feeds.
 */
@AssistedInject
class MissingSourceViewModel(
    @Assisted private val sourceId: Long,
    private val extensions: ExtensionManagement,
    private val compatibility: ExtensionCompatibility,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(sourceId: Long): MissingSourceViewModel
    }

    private val _sheetShown = MutableStateFlow(false)
    val sheetShown: StateFlow<Boolean> = _sheetShown.asStateFlow()

    /** `null` when no added store lists it, or none that this app can install from. */
    val listing: StateFlow<Extension.Available?> = extensions.listingsBySource
        // Only the library's missing sources read the stores' lists otherwise, and a feed's source may be in none
        .onStart { viewModelScope.launchIO { extensions.fetchListingsOnce() } }
        .map { listings -> listings[sourceId]?.takeIf { compatibility.cantInstall(it) == null } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    private val ownStep = MutableStateFlow<InstallStep>(InstallStep.Idle)

    /**
     * The step of the listed extension's install wherever in the app it started, as for another source of the same
     * extension; once none is under way, how this model's last one ended.
     */
    val installStep: StateFlow<InstallStep> = combine(listing, extensions.installSteps, ownStep) {
            listing,
            steps,
            own,
        ->
        listing?.let { steps[it.pkgName] } ?: own
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), InstallStep.Idle)

    /** False where extensions can't be installed; entries then don't offer their missing-source sheet. */
    val isOffered: Boolean
        get() = extensions.isInstallOffered

    fun showSheet() {
        _sheetShown.value = true
    }

    fun dismissSheet() {
        _sheetShown.value = false
    }

    fun install(listing: Extension.Available) {
        viewModelScope.launchIO {
            extensions.install(listing)
                .takeWhile {
                    ownStep.value = it
                    !it.isCompleted()
                }
                .collect {}
            // Once installed the source is no longer missing, which leaves nothing for the sheet to offer
            if (ownStep.value == InstallStep.Installed) dismissSheet()
        }
    }
}
