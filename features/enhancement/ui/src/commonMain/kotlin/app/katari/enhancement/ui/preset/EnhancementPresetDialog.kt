package app.katari.enhancement.ui.preset

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.EnhancementPresetGroup
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.preset.EnhancementWork
import app.katari.enhancement.api.provider.EnhancementProviderId
import app.katari.enhancement.api.provider.KnownEnhancementProvider
import app.katari.enhancement.api.provider.runs
import app.katari.enhancement.api.provider.unavailableReason
import app.katari.enhancement.api.user.UserUpscalerDescription
import app.katari.enhancement.api.user.UserUpscalers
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
import kotlin.reflect.KClass

/**
 * The upscaling setting's choices for presets of the [work] kind: Off, then each provider's presets under its name, with
 * what each costs. Presets a provider groups into one choice are listed once; choosing the group keeps a [selected]
 * member and otherwise picks the group's first pick. A preset whose models aren't downloaded asks to download them
 * first, and [onSelect] gets the approvals with it; turning the download down keeps [selected], as dismissing does. An
 * added model [selected] picks that this device lacks stays listed with the others, chosen but greyed out. Servers are
 * asked for what they offer as it opens.
 */
@Composable
fun EnhancementPresetDialog(
    catalog: EnhancementCatalog,
    work: KClass<out EnhancementWork>,
    upscalers: UserUpscalers,
    modelStates: Map<ModelArtifactDescriptor, ModelArtifactState>,
    selected: String,
    onSelect: (preset: String, approvals: List<ModelArtifactDownloadApproval>) -> Unit,
    onDismissRequest: () -> Unit,
) {
    LaunchedEffect(catalog) { catalog.refreshServers() }
    var approving by remember { mutableStateOf<EnhancementPresetStatus.Models?>(null) }
    approving?.let { status ->
        ModelArtifactDownloadApprovalDialog(
            artifacts = status.toDownload,
            onApprove = { onSelect(status.preset.id.value, it) },
            onDismiss = onDismissRequest,
        )
        return
    }
    val presets by catalog.presets.collectAsState()
    val missing by remember(upscalers, selected, presets) {
        presets.takeIf { all -> all.none { it.id.value == selected && catalog.runs(it) } }
            ?.let { runCatching { EnhancementPresetId(selected) }.getOrNull() }
            ?.let(upscalers::description)
            ?: flowOf(null)
    }.collectAsState(null)
    val options = remember(presets, work, selected, missing) {
        presetOptions(
            catalog,
            presets.filter { work.isInstance(it.work) },
            selected,
            missing?.let {
                PresetOption.Missing(upscalers.provider, it)
            },
        )
    }
    val offLabel = stringResource(MR.strings.off)
    val labels = options.associateWith { option ->
        when (option) {
            PresetOption.Off -> offLabel
            is PresetOption.Provider -> option.provider.name
            is PresetOption.Preset -> option.title()
            is PresetOption.Missing -> option.model.name
        }
    }
    ChoiceDialog(
        title = stringResource(MR.strings.pref_image_upscaling),
        options = options,
        optionLabel = labels::getValue,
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
                val status = EnhancementPresetStatus.Models(
                    preset = option.preset,
                    models = option.models,
                    states = modelStates,
                )
                PresetRow(
                    title = option.title(),
                    subtitle = option.subtitle(),
                    status = status,
                    unavailableReason = catalog.unavailableReason(option.preset.provider),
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
    title: String,
    subtitle: String,
    status: EnhancementPresetStatus.Models,
    unavailableReason: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val summary = modelArtifactsSummary(status.models, status.states)
    val licences = status.models.map { it.license.name }.distinct()
    val facts = unavailableReason?.let(::listOf) ?: (licences + listOfNotNull(summary?.text))
    ChoiceRow(
        title = title,
        subtitle = subtitle,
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

    data class Provider(val provider: KnownEnhancementProvider) : PresetOption

    /** A preset, or the [group] it belongs to, listed once with the member a choice of it picks. */
    data class Preset(
        val preset: EnhancementPreset,
        val group: EnhancementPresetGroup?,
        val models: List<ModelArtifactDescriptor>,
    ) : PresetOption {
        @Composable
        fun title(): String = group?.let { stringResource(it.name) } ?: preset.displayName()

        @Composable
        fun subtitle(): String = group?.let { stringResource(it.description) } ?: preset.description()
    }

    data class Missing(val provider: EnhancementProviderId, val model: UserUpscalerDescription) : PresetOption
}

private fun presetOptions(
    catalog: EnhancementCatalog,
    all: List<EnhancementPreset>,
    selected: String,
    missing: PresetOption.Missing?,
): List<PresetOption> = listOf(PresetOption.Off) + catalog.providers.flatMap { provider ->
    val own = all.filter { it.provider == provider.id }
    val presets = own.mapNotNull { preset ->
        val group = preset.choice?.group ?: return@mapNotNull PresetOption.Preset(
            preset,
            group = null,
            models = catalog.models(preset.id),
        )
        if (preset.id != group.firstPick) return@mapNotNull null
        val pick = own.firstOrNull { it.id.value == selected && it.choice?.group?.id == group.id } ?: preset
        PresetOption.Preset(pick, group, catalog.models(pick.id))
    } + listOfNotNull(missing?.takeIf { it.provider == provider.id })
    if (presets.isEmpty()) emptyList() else listOf(PresetOption.Provider(provider)) + presets
}
