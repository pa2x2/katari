package app.katari.enhancement.ui.preset

import androidx.compose.runtime.Composable
import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.runsHere
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import app.katari.enhancement.api.provider.unavailableReason as providerUnavailableReason

/** Why [preset] can't run in this build or on this device, or null when it runs. */
@Composable
fun EnhancementCatalog.unavailableReason(preset: EnhancementPreset): String? =
    providerUnavailableReason(preset.provider) ?: if (preset.work.runsHere) null else cantRunHereReason()

/** Why this device's viewers can't run a preset's work that only runs elsewhere. */
@Composable
fun cantRunHereReason(): String =
    // Compute shaders are the only work some devices' viewers run and others' don't
    stringResource(MR.strings.video_enhancement_compute_not_here)
