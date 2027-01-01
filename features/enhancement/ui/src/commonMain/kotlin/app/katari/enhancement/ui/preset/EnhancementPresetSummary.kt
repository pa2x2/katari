package app.katari.enhancement.ui.preset

import androidx.compose.runtime.Composable
import app.katari.model.artifacts.ui.state.modelArtifactFailureLabel
import app.katari.model.artifacts.ui.state.modelArtifactsSummary
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The upscaling setting's value as a row's subtitle says it: the preset as lists name it, whose group's rows follow the
 * row, and what it waits for until it can run.
 */
@Composable
fun enhancementPresetSummary(status: EnhancementPresetStatus): String = when (status) {
    EnhancementPresetStatus.Off -> stringResource(MR.strings.off)
    is EnhancementPresetStatus.Unavailable -> when (val missing = status.missing) {
        is EnhancementPresetStatus.Unavailable.Missing.Model ->
            stringResource(MR.strings.named_not_on_this_device, missing.name)
        is EnhancementPresetStatus.Unavailable.Missing.ServerUpscaler ->
            listOf(missing.name, stringResource(MR.strings.engine_status_setup_required)).joinToLine()
        null -> stringResource(MR.strings.image_enhancement_model_missing)
    }
    is EnhancementPresetStatus.CantRunHere ->
        listOf(status.preset.listedName(), status.limit.reason()).joinToLine()
    is EnhancementPresetStatus.Models -> {
        val waiting = status.failure?.let { modelArtifactFailureLabel(it) }
            ?: modelArtifactsSummary(status.models, status.states)?.takeIf { it.pending }?.text
        listOfNotNull(status.preset.listedName(), waiting).joinToLine()
    }
}
