package eu.kanade.presentation.more.settings.screen.imageenhancement.user

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.entry.interactions.media.EntryViewerSettingsFeature
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.viewer.settings.ViewerSettingOverrideRepository
import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.user.UserUpscaler
import app.katari.image.enhancement.api.user.UserUpscalers
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import tachiyomi.core.common.storage.StorageFileResolver

/**
 * The models the user added, the one whose dialog is open, and their removal, which asks first while series or the
 * profile's default upscaling use the model. Their choices stay, so adding the model again brings them back.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class UserModelsViewModel(
    val upscalers: UserUpscalers,
    val files: StorageFileResolver,
    private val overrides: ViewerSettingOverrideRepository,
    viewerSettings: () -> EntryViewerSettingsFeature,
) : ViewModel() {
    private val setting = viewerSettings().destinations.map { it.settings }
        .filterIsInstance<MangaReaderSettings>().first().display.imageEnhancementPreset

    val opened: StateFlow<ImageEnhancementPresetId?>
        field = MutableStateFlow<ImageEnhancementPresetId?>(null)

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
        viewModelScope.launch { upscalers.rename(model.preset, name) }
    }

    fun remove(model: UserUpscaler) {
        opened.value = null
        viewModelScope.launch {
            val series = overrides.countWithValue(setting.id, setting.codec.encode(model.preset.value)).toInt()
            val startsEverySeries = setting.profilePreference.get() == model.preset.value
            if (series == 0 && !startsEverySeries) {
                upscalers.remove(model.preset)
            } else {
                removing.value = ModelRemoval(model, series, startsEverySeries)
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
 * @property series how many series, in every profile, pick the model for themselves.
 * @property startsEverySeries whether it is the profile's default upscaling.
 */
class ModelRemoval(
    val model: UserUpscaler,
    val series: Int,
    val startsEverySeries: Boolean,
)
