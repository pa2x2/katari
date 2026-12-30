package app.katari.enhancement.ui.preset

import androidx.compose.runtime.Composable
import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.PlayerShaderLimit
import app.katari.enhancement.api.preset.limit
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import app.katari.enhancement.api.provider.unavailableReason as providerUnavailableReason

/** Why [preset] can't run in this build or on this device, or null when it runs. */
@Composable
fun EnhancementCatalog.unavailableReason(preset: EnhancementPreset): String? =
    providerUnavailableReason(preset.provider)?.let { stringResource(it) } ?: preset.work.limit?.let { it.reason() }

/**
 * Why [preset], listed among upscalers, can't be picked, or null when it can. A grouped preset answers for its
 * provider only, so the group stays choosable while its rows grey out the options this device can't run.
 */
@Composable
fun EnhancementCatalog.listedUnavailableReason(preset: EnhancementPreset): String? =
    if (preset.choice != null) {
        providerUnavailableReason(preset.provider)?.let { stringResource(it) }
    } else {
        unavailableReason(preset)
    }

/** Why this device's player can't run shaders that need what [this] names. */
@Composable
fun PlayerShaderLimit.reason(): String = stringResource(
    when (this) {
        PlayerShaderLimit.ComputeShaders -> MR.strings.video_enhancement_compute_not_here
        PlayerShaderLimit.PassTextures -> MR.strings.video_enhancement_textures_not_here
    },
)
