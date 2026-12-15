package app.katari.text.recognition.ui.languages

import androidx.compose.runtime.Composable
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.model.artifacts.ui.state.modelArtifactsSummary
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole

/** Where the models a row's pipeline needs stand, in the primary tone until they are all downloaded. */
@Composable
internal fun TextRecognitionLanguageModelStatus(
    models: List<ModelArtifactDescriptor>,
    states: Map<ModelArtifactDescriptor, ModelArtifactState>,
) {
    val summary = modelArtifactsSummary(models, states) ?: return
    Text(
        text = summary.text,
        role = TextRole.Supporting,
        tone = if (summary.pending) ContentTone.Primary else ContentTone.Inherit,
    )
}
