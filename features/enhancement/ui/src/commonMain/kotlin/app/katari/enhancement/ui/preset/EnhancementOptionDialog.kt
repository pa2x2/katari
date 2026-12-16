package app.katari.enhancement.ui.preset

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.preset.EnhancementOptionRow
import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.withOption
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.presentation.kit.dialog.ChoiceDialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.ChoiceRow
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The options of one of [preset]'s group's rows, such as its strengths; picking one picks the preset of the group that
 * takes it and keeps the other rows' options. A preset whose models aren't downloaded asks to download them first; one
 * this device can't run is greyed out with the reason.
 */
@Composable
fun EnhancementOptionDialog(
    catalog: EnhancementCatalog,
    preset: EnhancementPreset,
    row: EnhancementOptionRow,
    modelStates: Map<ModelArtifactDescriptor, ModelArtifactState>,
    onSelect: (preset: String, approvals: List<ModelArtifactDownloadApproval>) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val pick = rememberPresetPick(onSelect)
    if (pick.approving != null) {
        PresetDownloadApproval(pick, onDismissRequest)
        return
    }
    val presets by catalog.presets.collectAsState()
    val selected = preset.choice?.option(row)
    val labels = row.options.associateWith { stringResource(it.label) }
    ChoiceDialog(
        title = stringResource(row.label),
        options = row.options.filter { preset.withOption(row, it, presets) != null },
        optionLabel = labels::getValue,
        onDismissRequest = onDismissRequest,
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onClick = onDismissRequest),
    ) { option ->
        val other = preset.withOption(row, option, presets)
        val unavailable = other?.let { catalog.unavailableReason(it) }
        ChoiceRow(
            title = labels.getValue(option),
            subtitle = unavailable ?: option.description?.let { stringResource(it) },
            selected = option == selected,
            enabled = unavailable == null,
            onClick = {
                other?.let { pick.pick(EnhancementPresetStatus.Models(it, catalog.models(it.id), modelStates)) }
            },
        )
    }
}
