package app.katari.model.artifacts.ui.approval

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.descriptor.ModelArtifactHosting
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.model.artifacts.ui.state.formatModelArtifactSize
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.CheckRow
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource
import java.net.URI
import java.net.URISyntaxException

/**
 * Discloses size, license, and origin of [artifacts] and turns the user's confirmation into download approvals.
 * This is the only way hosts should obtain a [ModelArtifactDownloadApproval].
 *
 * @param purpose what the models do where they are asked for, and what leaves the device then.
 */
@Composable
fun ModelArtifactDownloadApprovalDialog(
    artifacts: List<ModelArtifactDescriptor>,
    purpose: StringResource,
    onApprove: (List<ModelArtifactDownloadApproval>) -> Unit,
    onDismiss: () -> Unit,
) {
    var allowMetered by remember { mutableStateOf(false) }
    Dialog(
        onDismissRequest = onDismiss,
        title = stringResource(MR.strings.model_artifacts_approval_title),
        confirm = DialogAction(
            label = stringResource(MR.strings.action_download),
            onClick = {
                onApprove(artifacts.map { ModelArtifactDownloadApproval(it, allowMeteredNetwork = allowMetered) })
            },
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismiss),
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
        ) {
            Text(stringResource(purpose), role = TextRole.Body)
            artifacts.forEach { artifact -> ArtifactDisclosure(artifact) }
            Text(
                text = stringResource(
                    MR.strings.model_artifacts_approval_total,
                    formatModelArtifactSize(artifacts.sumOf(ModelArtifactDescriptor::sizeBytes)),
                ),
                role = TextRole.SectionTitle,
            )
            CheckRow(
                title = stringResource(MR.strings.model_artifacts_approval_allow_metered),
                checked = allowMetered,
                onCheckedChange = { allowMetered = it },
            )
        }
    }
}

@Composable
private fun ArtifactDisclosure(artifact: ModelArtifactDescriptor) {
    Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xxs)) {
        Text(
            text = joinToLine(artifact.displayName, formatModelArtifactSize(artifact.sizeBytes)),
            role = TextRole.ItemTitle,
        )
        Text(
            text = stringResource(MR.strings.model_artifacts_approval_license, artifact.license.name),
            role = TextRole.Supporting,
        )
        val hosting = artifact.hosting
        Text(
            text = when (hosting) {
                is ModelArtifactHosting.Upstream ->
                    stringResource(MR.strings.model_artifacts_approval_source, hosting.sourceUrl.location())
                is ModelArtifactHosting.Project ->
                    stringResource(MR.strings.model_artifacts_approval_project_hosted, hosting.upstreamUrl.location())
            },
            role = TextRole.Supporting,
        )
    }
}

/** Host and path of a publication URL, without scheme or query. */
private fun String.location(): String {
    val uri = try {
        URI(this)
    } catch (_: URISyntaxException) {
        return this
    }
    return uri.host?.let { it + uri.path.orEmpty() } ?: this
}
