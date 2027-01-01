package app.katari.text.recognition.ui.picker.pipeline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.model.artifacts.ui.state.formatModelArtifactSize
import app.katari.model.artifacts.ui.state.modelArtifactStateLabel
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.text.recognition.api.provider.TextRecognitionBuildAvailability
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A pipeline as a choice, with why this build cannot run it or the state of the models it needs and the action that
 * downloads them or cancels their download.
 */
@Composable
internal fun TextRecognitionPipelineRow(
    option: TextRecognitionPipelineOption,
    title: String,
    description: String,
    selected: Boolean,
    onSelect: () -> Unit,
    onDownload: (List<ModelArtifactDescriptor>) -> Unit,
    onCancelDownload: (List<ModelArtifactDescriptor>) -> Unit,
) {
    ChoiceRow(
        title = title,
        selected = selected,
        onClick = onSelect,
        subtitle = description,
        enabled = option.included,
        below = if (option.excludedBy != null || option.models.isNotEmpty()) {
            {
                Column(
                    modifier = Modifier.padding(top = KatariTheme.spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
                ) {
                    PipelineState(option)
                    PipelineModelsAction(option, onDownload, onCancelDownload)
                }
            }
        } else {
            null
        },
    )
}

@Composable
private fun PipelineState(option: TextRecognitionPipelineOption) {
    val excludedBy = option.excludedBy
    when {
        excludedBy != null -> Text(
            text = (excludedBy.buildAvailability as? TextRecognitionBuildAvailability.NotIncluded)
                ?.let { stringResource(it.reason) }
                ?: stringResource(excludedBy.name),
            role = TextRole.Body,
            tone = ContentTone.Error,
        )
        option.models.isEmpty() -> Unit
        option.models.all { (_, state) -> state is ModelArtifactState.Installed } -> Text(
            text = stringResource(MR.strings.text_recognition_settings_models_ready),
            role = TextRole.Supporting,
        )
        else -> option.models.forEach { (descriptor, state) ->
            Text(
                text = stringResource(
                    MR.strings.name_value,
                    descriptor.displayName,
                    modelArtifactStateLabel(descriptor, state),
                ),
                role = TextRole.Supporting,
            )
        }
    }
}

@Composable
private fun PipelineModelsAction(
    option: TextRecognitionPipelineOption,
    onDownload: (List<ModelArtifactDescriptor>) -> Unit,
    onCancelDownload: (List<ModelArtifactDescriptor>) -> Unit,
) {
    if (option.excludedBy != null) return
    when {
        option.downloadingModels.isNotEmpty() -> Button(
            label = stringResource(MR.strings.action_cancel),
            onClick = { onCancelDownload(option.downloadingModels) },
            style = ButtonStyle.Text,
        )
        option.missingModels.isNotEmpty() -> Button(
            label = stringResource(
                MR.strings.text_recognition_settings_download_models,
                formatModelArtifactSize(option.missingModels.sumOf { it.sizeBytes }),
            ),
            onClick = { onDownload(option.missingModels) },
            style = ButtonStyle.Tonal,
        )
    }
}
