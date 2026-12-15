package app.katari.image.enhancement.ui.preset

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.katari.image.enhancement.api.ImageEnhancementFeature
import app.katari.image.enhancement.api.preset.ImageEnhancementPreset
import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.provider.ImageEnhancementProviderId
import app.katari.image.enhancement.api.provider.KnownImageEnhancementProvider
import app.katari.image.enhancement.api.provider.runs
import app.katari.image.enhancement.api.provider.unavailableReason
import app.katari.image.enhancement.api.user.UserUpscalerDescription
import app.katari.image.enhancement.api.user.UserUpscalers
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.model.artifacts.ui.approval.ModelArtifactDownloadApprovalDialog
import app.katari.model.artifacts.ui.state.modelArtifactsSummary
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.ChoiceDialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.presentation.kit.list.RowGroupSubheader
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole
import kotlinx.coroutines.flow.flowOf
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The upscaling setting's choices: Off, then each provider's presets under its name, with what each costs. A preset
 * whose models aren't downloaded asks to download them first, and [onSelect] gets the approvals with it; turning the
 * download down keeps [selected], as dismissing does. An added model [selected] picks that this device lacks stays
 * listed with the others, chosen but greyed out. Servers are asked for what they offer as it opens.
 */
@Composable
fun ImageEnhancementPresetDialog(
    feature: ImageEnhancementFeature,
    upscalers: UserUpscalers,
    modelStates: Map<ModelArtifactDescriptor, ModelArtifactState>,
    selected: String,
    onSelect: (preset: String, approvals: List<ModelArtifactDownloadApproval>) -> Unit,
    onDismissRequest: () -> Unit,
) {
    LaunchedEffect(feature) { feature.refreshServers() }
    var approving by remember { mutableStateOf<ImageEnhancementPresetStatus.Models?>(null) }
    approving?.let { status ->
        ModelArtifactDownloadApprovalDialog(
            artifacts = status.toDownload,
            onApprove = { onSelect(status.preset.id.value, it) },
            onDismiss = onDismissRequest,
        )
        return
    }
    val presets by feature.presets.collectAsState()
    val missing by remember(upscalers, selected, presets) {
        presets.takeIf { all -> all.none { it.id.value == selected && feature.runs(it) } }
            ?.let { runCatching { ImageEnhancementPresetId(selected) }.getOrNull() }
            ?.let(upscalers::description)
            ?: flowOf(null)
    }.collectAsState(null)
    val options = remember(presets, missing) {
        presetOptions(feature, presets, missing?.let { PresetOption.Missing(upscalers.provider, it) })
    }
    val offLabel = stringResource(MR.strings.off)
    ChoiceDialog(
        title = stringResource(MR.strings.pref_image_upscaling),
        options = options,
        optionLabel = { option ->
            when (option) {
                PresetOption.Off -> offLabel
                is PresetOption.Provider -> option.provider.name
                is PresetOption.Preset -> option.preset.displayName
                is PresetOption.Missing -> option.model.name
            }
        },
        onDismissRequest = onDismissRequest,
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onClick = onDismissRequest),
    ) { option ->
        when (option) {
            PresetOption.Off -> ChoiceRow(
                title = offLabel,
                selected = selected.isEmpty(),
                onClick = { onSelect("", emptyList()) },
            )
            is PresetOption.Provider -> RowGroupSubheader(option.provider.name)
            is PresetOption.Preset -> {
                val status = ImageEnhancementPresetStatus.Models(
                    preset = option.preset,
                    models = option.models,
                    states = modelStates,
                )
                PresetRow(
                    status = status,
                    unavailableReason = feature.unavailableReason(option.preset.provider),
                    selected = selected == option.preset.id.value,
                    onClick = {
                        if (status.toDownload.isEmpty()) {
                            onSelect(option.preset.id.value, emptyList())
                        } else {
                            approving = status
                        }
                    },
                )
            }
            is PresetOption.Missing -> ChoiceRow(
                title = option.model.name,
                subtitle = option.model.summary,
                selected = true,
                enabled = false,
                onClick = {},
                below = {
                    Text(stringResource(MR.strings.image_enhancement_model_not_here), role = TextRole.Supporting)
                },
            )
        }
    }
}

@Composable
private fun PresetRow(
    status: ImageEnhancementPresetStatus.Models,
    unavailableReason: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val summary = modelArtifactsSummary(status.models, status.states)
    val licences = status.models.map { it.license.name }.distinct()
    val facts = unavailableReason?.let(::listOf) ?: (licences + listOfNotNull(summary?.text))
    ChoiceRow(
        title = status.preset.displayName,
        subtitle = status.preset.description,
        selected = selected,
        enabled = unavailableReason == null,
        onClick = onClick,
        below = facts.takeIf { it.isNotEmpty() }?.let {
            {
                Text(
                    text = it.joinToString(" · "),
                    role = TextRole.Supporting,
                    tone = if (unavailableReason == null && summary?.pending == true) {
                        ContentTone.Primary
                    } else {
                        ContentTone.Inherit
                    },
                )
            }
        },
    )
}

private sealed interface PresetOption {
    data object Off : PresetOption

    data class Provider(val provider: KnownImageEnhancementProvider) : PresetOption

    data class Preset(
        val preset: ImageEnhancementPreset,
        val models: List<ModelArtifactDescriptor>,
    ) : PresetOption

    data class Missing(val provider: ImageEnhancementProviderId, val model: UserUpscalerDescription) : PresetOption
}

private fun presetOptions(
    feature: ImageEnhancementFeature,
    all: List<ImageEnhancementPreset>,
    missing: PresetOption.Missing?,
): List<PresetOption> = listOf(PresetOption.Off) + feature.providers.flatMap { provider ->
    val presets = all.filter { it.provider == provider.id }.map { PresetOption.Preset(it, feature.models(it.id)) } +
        listOfNotNull(missing?.takeIf { it.provider == provider.id })
    if (presets.isEmpty()) emptyList() else listOf(PresetOption.Provider(provider)) + presets
}
