package app.katari.model.artifacts.ui.state

import androidx.compose.runtime.Composable
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.state.ModelArtifactState
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Where a choice's models stand together, as its row says it. [pending] until every one of them is downloaded. */
data class ModelArtifactsSummary(
    val text: String,
    val pending: Boolean,
)

/**
 * Whether [models] are downloaded, downloading or waiting for a network, or still missing and how large they are;
 * null for a choice without models.
 */
@Composable
fun modelArtifactsSummary(
    models: List<ModelArtifactDescriptor>,
    states: Map<ModelArtifactDescriptor, ModelArtifactState>,
): ModelArtifactsSummary? {
    if (models.isEmpty()) return null
    val modelStates = models.map { it to (states[it] ?: ModelArtifactState.NotInstalled) }
    val missing = modelStates.filter { (_, state) ->
        state !is ModelArtifactState.Installed && state !is ModelArtifactState.InProgress
    }
    val waiting = modelStates.firstOrNull { (_, state) -> state is ModelArtifactState.WaitingForNetwork }
    val text = when {
        modelStates.any { (_, state) -> state is ModelArtifactState.Downloading } ->
            stringResource(MR.strings.model_artifacts_downloading)
        waiting != null -> modelArtifactStateLabel(waiting.first, waiting.second)
        modelStates.any { (_, state) -> state is ModelArtifactState.Preparing } ->
            stringResource(MR.strings.model_artifacts_preparing)
        missing.isNotEmpty() -> stringResource(
            MR.strings.model_artifacts_needed,
            formatModelArtifactSize(missing.sumOf { (model, _) -> model.sizeBytes }),
        )
        else -> return ModelArtifactsSummary(stringResource(MR.strings.model_artifacts_downloaded), pending = false)
    }
    return ModelArtifactsSummary(text, pending = true)
}
