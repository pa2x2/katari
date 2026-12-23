package app.katari.model.artifacts.ui.state

import androidx.compose.runtime.Composable
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.state.ModelArtifactState
import tachiyomi.i18n.MR
import tachiyomi.i18n.model_artifacts_downloading_amount
import tachiyomi.i18n.model_artifacts_preparing
import tachiyomi.presentation.core.i18n.stringResource

/**
 * How far the download of [models], whose [states] are in the same order, is as one line for all of them, or what
 * stopped it; null while none is under way.
 */
@Composable
fun modelDownloadProgress(models: List<ModelArtifactDescriptor>, states: List<ModelArtifactState>): String? {
    states.filterIsInstance<ModelArtifactState.Failed>().firstOrNull()?.let {
        return modelArtifactFailureLabel(it.failure)
    }
    val stated = states.zip(models)
    if (states.any { it is ModelArtifactState.Downloading }) {
        val done = stated.sumOf { (state, model) ->
            when (state) {
                is ModelArtifactState.Downloading -> state.downloadedBytes
                ModelArtifactState.Preparing, is ModelArtifactState.Installed -> model.sizeBytes
                else -> 0L
            }
        }
        return stringResource(
            MR.strings.model_artifacts_downloading_amount,
            formatModelArtifactSize(done),
            formatModelArtifactSize(models.sumOf { it.sizeBytes }),
        )
    }
    stated.firstOrNull { (state, _) -> state is ModelArtifactState.WaitingForNetwork }?.let { (state, model) ->
        return modelArtifactStateLabel(model, state)
    }
    return if (ModelArtifactState.Preparing in states) stringResource(MR.strings.model_artifacts_preparing) else null
}
