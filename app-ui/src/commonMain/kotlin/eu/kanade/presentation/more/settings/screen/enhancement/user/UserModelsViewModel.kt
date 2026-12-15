package eu.kanade.presentation.more.settings.screen.enhancement.user

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.preset.EnhancementWork
import app.katari.enhancement.api.user.UserUpscaler
import app.katari.enhancement.api.user.UserUpscalers
import app.katari.entry.interactions.media.EntryViewerSettingsFeature
import app.katari.entry.viewer.settings.ViewerSettingOverrideRepository
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.presentation.more.settings.screen.enhancement.pictureEnhancement
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import tachiyomi.core.common.storage.StorageFileResolver

/**
 * The upscalers the user added, the one whose dialog is open, and their removal, which asks first while series or a
 * viewer's default upscaling use it. Their choices stay, so adding it again brings them back.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class UserModelsViewModel(
    val upscalers: UserUpscalers,
    val files: StorageFileResolver,
    private val catalog: EnhancementCatalog,
    private val overrides: ViewerSettingOverrideRepository,
    viewerSettings: () -> EntryViewerSettingsFeature,
) : ViewModel() {
    private val settings by lazy {
        viewerSettings().destinations.mapNotNull { it.settings.pictureEnhancement?.preset }
    }

    val opened: StateFlow<EnhancementPresetId?>
        field = MutableStateFlow<EnhancementPresetId?>(null)

    val removing: StateFlow<ModelRemoval?>
        field = MutableStateFlow<ModelRemoval?>(null)

    fun open(model: UserUpscaler) {
        opened.value = model.preset
    }

    fun close() {
        opened.value = null
    }

    fun rename(model: UserUpscaler, name: String) {
        opened.value = null
        upscalers.rename(model.preset, name)
    }

    fun remove(model: UserUpscaler) {
        opened.value = null
        val work = catalog.presets.value.firstOrNull { it.id == model.preset }?.work ?: return
        viewModelScope.launch {
            val value = model.preset.value
            val series = settings.sumOf { overrides.countWithValue(it.id, it.codec.encode(value)) }.toInt()
            val startsEverySeries = settings.any { it.profilePreference.get() == value }
            if (series == 0 && !startsEverySeries) {
                upscalers.remove(model.preset)
            } else {
                removing.value = ModelRemoval(model, work, series, startsEverySeries)
            }
        }
    }

    fun confirmRemoval() {
        val removal = removing.value ?: return
        removing.value = null
        viewModelScope.launch { upscalers.remove(removal.model.preset) }
    }

    fun cancelRemoval() {
        removing.value = null
    }
}

/**
 * @property work what runs the upscaler, which tells the viewer whose series lose it.
 * @property series how many series, in every profile, pick the model for themselves.
 * @property startsEverySeries whether it is the profile's default upscaling.
 */
class ModelRemoval(
    val model: UserUpscaler,
    val work: EnhancementWork,
    val series: Int,
    val startsEverySeries: Boolean,
)
