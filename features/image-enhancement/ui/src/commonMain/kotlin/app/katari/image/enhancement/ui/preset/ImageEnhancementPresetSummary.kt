package app.katari.image.enhancement.ui.preset

import androidx.compose.runtime.Composable
import app.katari.model.artifacts.ui.state.modelArtifactFailureLabel
import app.katari.model.artifacts.ui.state.modelArtifactsSummary
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The upscaling setting's value as a row's subtitle says it: the preset, and what it waits for until it can run. */
@Composable
fun imageEnhancementPresetSummary(status: ImageEnhancementPresetStatus): String = when (status) {
    ImageEnhancementPresetStatus.Off -> stringResource(MR.strings.off)
    is ImageEnhancementPresetStatus.Unavailable -> when (val missing = status.missing) {
        is ImageEnhancementPresetStatus.Unavailable.Missing.Model ->
            stringResource(MR.strings.image_enhancement_named_model_missing, missing.name)
        is ImageEnhancementPresetStatus.Unavailable.Missing.ServerUpscaler ->
            listOf(missing.name, stringResource(MR.strings.engine_status_setup_required)).joinToString(" · ")
        null -> stringResource(MR.strings.image_enhancement_model_missing)
    }
    is ImageEnhancementPresetStatus.Models -> {
        val waiting = status.failure?.let { modelArtifactFailureLabel(it) }
            ?: modelArtifactsSummary(status.models, status.states)?.takeIf { it.pending }?.text
        listOfNotNull(status.preset.displayName, waiting).joinToString(" · ")
    }
}
