package app.katari.enhancement.ui.preset

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.model.artifacts.ui.approval.ModelArtifactDownloadApprovalDialog
import tachiyomi.i18n.*

/**
 * Picking a preset in a choice dialog: a preset whose models are all here is picked at once, and one that lacks some
 * asks to download them first, in [PresetDownloadApproval] shown in the dialog's place while [approving] is set.
 */
internal class PresetPick(
    private val state: MutableState<EnhancementPresetStatus.Models?>,
    private val onSelect: (preset: String, approvals: List<ModelArtifactDownloadApproval>) -> Unit,
) {
    val approving: EnhancementPresetStatus.Models? get() = state.value

    fun pick(status: EnhancementPresetStatus.Models) {
        if (status.toDownload.isEmpty()) onSelect(status.preset.id.value, emptyList()) else state.value = status
    }

    fun approve(approvals: List<ModelArtifactDownloadApproval>) {
        approving?.let { onSelect(it.preset.id.value, approvals) }
    }
}

@Composable
internal fun rememberPresetPick(
    onSelect: (preset: String, approvals: List<ModelArtifactDownloadApproval>) -> Unit,
): PresetPick {
    val state = remember { mutableStateOf<EnhancementPresetStatus.Models?>(null) }
    return PresetPick(state, onSelect)
}

/** Turning the download down is [onDismissRequest], as dismissing the choice is, and keeps what was chosen before. */
@Composable
internal fun PresetDownloadApproval(pick: PresetPick, onDismissRequest: () -> Unit) {
    val status = pick.approving ?: return
    ModelArtifactDownloadApprovalDialog(
        artifacts = status.toDownload,
        purpose = MR.strings.models_enhance_pictures,
        onApprove = pick::approve,
        onDismiss = onDismissRequest,
    )
}
