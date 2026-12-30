package app.katari.enhancement.ui.status

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.enhancement.api.provider.EnhancementProviderId
import app.katari.enhancement.ui.preset.EnhancementPresetStatus
import app.katari.enhancement.ui.preset.reason
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.model.artifacts.ui.approval.ModelArtifactDownloadApprovalDialog
import app.katari.model.artifacts.ui.state.modelArtifactFailureLabel
import app.katari.model.artifacts.ui.state.modelArtifactStateLabel
import app.katari.model.artifacts.ui.state.modelArtifactsSummary
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.MessageRow
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What keeps the upscaling a setting picks from running, with the download, the added model, the server setup or the
 * answer that resolves it, or [enhancing], which says what is being enhanced while it is. [hold] is what keeps enhancing waiting
 * on the user, which [onResolve] answers. Shows nothing while upscaling is off or runs with nothing to say.
 */
@Composable
fun EnhancementStatusRow(
    status: EnhancementPresetStatus,
    enhancing: String?,
    onDownload: (List<ModelArtifactDownloadApproval>) -> Unit,
    onAddModel: (() -> Unit)?,
    onSetUp: (EnhancementProviderId) -> Unit,
    modifier: Modifier = Modifier,
    hold: ImageEnhancementHold? = null,
    onResolve: () -> Unit = {},
) {
    var approving by rememberSaveable { mutableStateOf(false) }
    val models = status as? EnhancementPresetStatus.Models
    if (approving && models != null) {
        ModelArtifactDownloadApprovalDialog(
            artifacts = models.toDownload,
            purpose = MR.strings.models_enhance_pictures,
            onApprove = {
                approving = false
                onDownload(it)
            },
            onDismiss = { approving = false },
        )
    }
    val missing = (status as? EnhancementPresetStatus.Unavailable)?.missing
    val message = when {
        missing is EnhancementPresetStatus.Unavailable.Missing.ServerUpscaler ->
            stringResource(
                MR.strings.image_enhancement_server_not_set_up,
                stringResource(missing.upscaler.provider.name),
            )
        missing is EnhancementPresetStatus.Unavailable.Missing.Model -> stringResource(
            MR.strings.image_enhancement_model_missing_file,
            missing.name,
            missing.description.fileName,
        )
        status is EnhancementPresetStatus.Unavailable -> stringResource(MR.strings.image_enhancement_model_missing)
        status is EnhancementPresetStatus.CantRunHere -> status.limit.reason()
        models == null -> return
        hold is ImageEnhancementHold.Disclosure ->
            stringResource(MR.strings.image_enhancement_server_not_allowed, stringResource(hold.provider.name))
        hold is ImageEnhancementHold.Unreachable ->
            stringResource(MR.strings.image_enhancement_server_unreachable, stringResource(hold.provider.name))
        !models.ready -> models.failure?.let { modelArtifactFailureLabel(it) }
            ?: models.models.firstNotNullOfOrNull { model ->
                (models.states[model] as? ModelArtifactState.Downloading)?.let { modelArtifactStateLabel(model, it) }
            }
            ?: modelArtifactsSummary(models.models, models.states)?.text
            ?: return
        enhancing != null -> enhancing
        else -> return
    }
    val approve = { approving = true }
    val action = when {
        missing is EnhancementPresetStatus.Unavailable.Missing.ServerUpscaler ->
            stringResource(MR.strings.action_set_up) to { onSetUp(missing.upscaler.provider.id) }
        status is EnhancementPresetStatus.Unavailable ->
            onAddModel?.let { stringResource(MR.strings.enhancement_add_model) to it }
        models == null -> null
        hold is ImageEnhancementHold.Disclosure -> stringResource(MR.strings.action_allow) to onResolve
        hold is ImageEnhancementHold.Unreachable -> stringResource(MR.strings.action_retry) to onResolve
        models.ready || models.toDownload.isEmpty() -> null
        models.failure != null -> stringResource(MR.strings.action_retry) to approve
        else -> stringResource(MR.strings.action_download) to approve
    }
    MessageRow(
        message = { Text(message) },
        modifier = modifier.fillMaxWidth(),
        leading = {
            if (models != null && models.ready && hold == null) {
                LoadingIndicator(modifier = Modifier.size(KatariTheme.sizes.iconSmall))
            }
        },
        controls = action?.let { (label, onClick) ->
            { Button(label = label, onClick = onClick, style = ButtonStyle.Text) }
        },
    )
}
