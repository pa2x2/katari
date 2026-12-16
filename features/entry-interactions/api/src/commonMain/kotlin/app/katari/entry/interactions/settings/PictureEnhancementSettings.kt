package app.katari.entry.interactions.settings

import app.katari.core.image.draw.ImageScaling
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.entry.viewer.settings.ViewerSettingCodec
import app.katari.entry.viewer.settings.ViewerSettingCodecs
import app.katari.entry.viewer.settings.ViewerSettingDefinition
import app.katari.entry.viewer.settings.ViewerSettingId
import app.katari.entry.viewer.settings.ViewerSettingScope
import tachiyomi.core.common.preference.Preference

/**
 * The upscaling, scaling filter and sharpening a viewer's pictures start with (pages in the manga reader, videos in the
 * player), each of which a series can change for itself. Every viewer declares them through here, under its own
 * [providerId] and with its own preferences, so they are stored, checked and shown alike.
 */
class PictureEnhancementSettings(
    providerId: String,
    /** The image enhancement preset's id, or empty for none. */
    presetPreference: Preference<String>,
    scalingPreference: Preference<ImageScaling>,
    /** From 0 (not at all) to 100, in [SHARPENING_STEPS]. */
    sharpeningPreference: Preference<Int>,
) {
    val preset: ViewerSettingDefinition<String> = definition(
        providerId,
        presetPreference,
        ViewerSettingCodecs.String,
        validate = { it.isEmpty() || runCatching { EnhancementPresetId(it) }.isSuccess },
    )

    val scaling: ViewerSettingDefinition<ImageScaling> = definition(
        providerId,
        scalingPreference,
        ViewerSettingCodecs.codec(
            encode = ImageScaling::name,
            decode = { encoded -> ImageScaling.entries.firstOrNull { it.name == encoded } },
        ),
    )

    val sharpening: ViewerSettingDefinition<Int> = definition(
        providerId,
        sharpeningPreference,
        ViewerSettingCodecs.Int,
        validate = { it in SHARPENING_STEPS },
    )

    val all: List<ViewerSettingDefinition<*>> = listOf(preset, scaling, sharpening)

    companion object {
        // Steps fine enough to tune the strength, coarse enough to land on a value by dragging
        val SHARPENING_STEPS = 0..100 step 10
    }
}

private fun <T> definition(
    providerId: String,
    preference: Preference<T>,
    codec: ViewerSettingCodec<T>,
    validate: (T) -> Boolean = { true },
) = ViewerSettingDefinition(
    id = ViewerSettingId(providerId, preference.key()),
    scope = ViewerSettingScope.PROFILE_WITH_ENTRY_OVERRIDE,
    processorDefault = preference.defaultValue(),
    profilePreference = preference,
    codec = codec,
    validate = validate,
)
