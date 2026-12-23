package eu.kanade.presentation.more.settings.screen.imageenhancement.compare

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.image.draw.ImageScaling
import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.ImageEnhancementFeature
import app.katari.enhancement.api.preparation.ImageEnhancementPreparation
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.request.ImageEnhancementRequest
import app.katari.enhancement.api.result.ImageEnhancementExecution
import app.katari.enhancement.api.user.UserUpscalers
import app.katari.enhancement.ui.image.decodeWhole
import app.katari.enhancement.ui.preset.EnhancementPresetStatus
import app.katari.enhancement.ui.preset.observePresetStatus
import app.katari.enhancement.ui.status.ImageEnhancementHolds
import app.katari.entry.interactions.media.EntryViewerSettingsFeature
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.viewer.settings.ViewerSettingBinder
import app.katari.entry.viewer.settings.asProfilePreference
import app.katari.model.artifacts.api.ModelArtifactStore
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.presentation.more.settings.screen.models.PickedImage
import eu.kanade.presentation.more.settings.screen.models.PickedImageDecoder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.core.common.storage.StorageFileResolver
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.storage.DocumentUri
import kotlin.time.Duration

/**
 * A picked picture beside the same picture enhanced as the [choices] say, enhanced again whenever the picture or the
 * upscaling changes or its models finish downloading. The choices start as every series does and count only here,
 * until [useForEverySeries] makes them the setting.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class ImageEnhancementCompareViewModel(
    val catalog: EnhancementCatalog,
    private val feature: ImageEnhancementFeature,
    val userUpscalers: UserUpscalers,
    val files: StorageFileResolver,
    private val store: ModelArtifactStore,
    private val pickedImages: PickedImageDecoder,
    binder: ViewerSettingBinder,
    viewerSettings: () -> EntryViewerSettingsFeature,
) : ViewModel() {
    private val display = viewerSettings().destinations.map { it.settings }
        .filterIsInstance<MangaReaderSettings>().first().display
    private val preset = binder.bind(display.pictureEnhancement.preset).asProfilePreference()
    private val scaling = binder.bind(display.pictureEnhancement.scaling).asProfilePreference()
    private val sharpening = binder.bind(display.pictureEnhancement.sharpening).asProfilePreference()

    val choices: StateFlow<ComparedEnhancement>
        field = MutableStateFlow(ComparedEnhancement(preset.get(), scaling.get(), sharpening.get()))

    /** Whether the choices differ from what every series starts with. */
    val differs: StateFlow<Boolean> = combine(
        choices,
        combine(preset.changes(), scaling.changes(), sharpening.changes(), ::ComparedEnhancement),
    ) { chosen, used -> chosen != used }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val picture = MutableStateFlow<PickedImage?>(null)

    val holds = ImageEnhancementHolds(catalog)

    val status: StateFlow<EnhancementPresetStatus> = choices
        .map { it.preset }
        .distinctUntilChanged()
        .flatMapLatest { catalog.observePresetStatus(store, userUpscalers, it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, EnhancementPresetStatus.Off)

    private val runnablePreset = status
        .map { status -> (status as? EnhancementPresetStatus.Models)?.takeIf { it.ready }?.preset?.id }
        .distinctUntilChanged()

    /** Null until a picture is picked. */
    val comparison: StateFlow<ImageComparison?> = combine(picture, runnablePreset, holds.attempts) {
            picture,
            preset,
            _,
        ->
        picture to preset
    }
        .flatMapLatest { (picture, preset) ->
            holds.clear()
            when {
                picture == null -> flowOf(null)
                preset == null -> flowOf(ImageComparison(picture.preview, ImageComparison.Outcome.Original))
                else -> flow {
                    emit(ImageComparison(picture.preview, ImageComparison.Outcome.Enhancing))
                    emit(ImageComparison(picture.preview, enhance(picture, preset)))
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun choose(change: (ComparedEnhancement) -> ComparedEnhancement) = choices.update(change)

    fun useForEverySeries() {
        val chosen = choices.value
        preset.set(chosen.preset)
        scaling.set(chosen.scaling)
        sharpening.set(chosen.sharpening)
    }

    fun pick(uri: DocumentUri) {
        viewModelScope.launch {
            withIOContext { pickedImages.decode(uri) }?.let { picture.value = it }
        }
    }

    fun download(approvals: List<ModelArtifactDownloadApproval>) = approvals.forEach(store::download)

    private suspend fun enhance(picture: PickedImage, preset: EnhancementPresetId): ImageComparison.Outcome {
        val preparation = feature.prepare(ImageEnhancementRequest(picture.pixels, preset))
        holds.heldBy(preparation)?.let(holds::report)
        val ready = preparation as? ImageEnhancementPreparation.Ready
            // What it waits for shows in the status row, and its end runs this again
            ?: return ImageComparison.Outcome.Original
        return when (val result = feature.enhance(ready.enhancement, kept = null, onScreen = { true })) {
            is ImageEnhancementExecution.Success -> withIOContext { result.image.decodeWhole(MAX_SHOWN_PIXELS) }
                ?.let { ImageComparison.Outcome.Enhanced(it, result.took) }
                ?: ImageComparison.Outcome.Failed(message = null)
            is ImageEnhancementExecution.PreparationChanged -> ImageComparison.Outcome.Original
            is ImageEnhancementExecution.Unreachable -> {
                holds.heldBy(result)?.let(holds::report)
                ImageComparison.Outcome.Original
            }
            is ImageEnhancementExecution.Failed -> ImageComparison.Outcome.Failed(result.message)
        }
    }

    private companion object {
        // 64 MB of pixels, below the most Android's canvas draws in one bitmap
        const val MAX_SHOWN_PIXELS = 4096L * 4096
    }
}

/** What a picture is enhanced with, as the settings of the same names store it. */
data class ComparedEnhancement(val preset: String, val scaling: ImageScaling, val sharpening: Int)

/** A picked picture, as it is, beside what enhancing it gave. */
class ImageComparison(
    val before: ImageBitmap,
    val outcome: Outcome,
) {
    sealed interface Outcome {
        /** Upscaling is off or can't run yet, so both sides show the picture, scaled by the filter on its side. */
        data object Original : Outcome

        data object Enhancing : Outcome

        /** @property took how long enhancing took, or null when the picture was enhanced earlier. */
        class Enhanced(val after: ImageBitmap, val took: Duration?) : Outcome

        class Failed(val message: String?) : Outcome
    }
}
