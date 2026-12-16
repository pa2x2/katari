package app.katari.entry.interactions.settings

import app.katari.core.image.draw.ImageScaling
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.ViewerSettingEntryBinder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** A series' [PictureEnhancementSettings], bound for the viewer showing it. */
class PictureEnhancementBindings(
    val preset: ViewerSettingBinding<String>,
    val scaling: ViewerSettingBinding<ImageScaling>,
    val sharpening: ViewerSettingBinding<Int>,
) {
    val all: List<ViewerSettingBinding<*>> get() = listOf(preset, scaling, sharpening)

    /** Whether the series' pictures are upscaled, scaled with a filter or sharpened now. */
    val enhances: Boolean
        get() = enhances(
            preset.state.value.effectiveValue,
            scaling.state.value.effectiveValue,
            sharpening.state.value.effectiveValue,
        )

    fun observeEnhances(): Flow<Boolean> =
        combine(preset.state, scaling.state, sharpening.state) { preset, scaling, sharpening ->
            enhances(preset.effectiveValue, scaling.effectiveValue, sharpening.effectiveValue)
        }.distinctUntilChanged()

    private fun enhances(preset: String, scaling: ImageScaling, sharpening: Int) =
        preset.isNotEmpty() || scaling != ImageScaling.STANDARD || sharpening > 0
}

fun ViewerSettingEntryBinder.bind(settings: PictureEnhancementSettings): PictureEnhancementBindings =
    PictureEnhancementBindings(bind(settings.preset), bind(settings.scaling), bind(settings.sharpening))
