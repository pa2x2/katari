package eu.kanade.presentation.more.settings.screen.enhancement

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.core.image.draw.ImageScaling
import app.katari.enhancement.api.preset.EnhancementWork
import app.katari.enhancement.api.user.UserUpscalers
import app.katari.enhancement.ui.preset.EnhancementOptionDialog
import app.katari.enhancement.ui.preset.EnhancementPresetDialog
import app.katari.enhancement.ui.preset.EnhancementPresetStatus
import app.katari.enhancement.ui.preset.enhancementPresetSummary
import app.katari.enhancement.ui.preset.observePresetModels
import app.katari.enhancement.ui.preset.observePresetStatus
import app.katari.entry.interactions.reader.settings.titleRes
import app.katari.entry.interactions.settings.PictureEnhancementSettings
import app.katari.entry.viewer.settings.asProfilePreference
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.model.artifacts.ui.approval.ModelArtifactDownloadApprovalDialog
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.more.settings.Preference
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.reflect.KClass
import tachiyomi.presentation.core.util.collectAsState as collectPreferenceAsState

/**
 * The upscaling, scaling filter and sharpening a viewer's series start with, as a group of rows titled [title]:
 * Upscaling offers presets of the [work] kind, the rows of a grouped preset (such as its mode and strength) follow it,
 * then the scaling filter and sharpening where [filtersRun], then [info]. Not [enabled], the rows are dimmed.
 */
@Composable
fun pictureEnhancementGroup(
    title: String,
    info: String,
    settings: PictureEnhancementSettings,
    work: KClass<out EnhancementWork>,
    upscalers: UserUpscalers,
    filtersRun: Boolean,
    enabled: Boolean = true,
): Preference.PreferenceGroup {
    val graph = LocalAppUiGraph.current
    val catalog = graph.enhancementCatalog
    val store = graph.modelArtifactStore
    val binder = graph.viewerSettingBinder
    val presetPreference = remember(binder, settings) { binder.bind(settings.preset).asProfilePreference() }
    val scalingPreference = remember(binder, settings) { binder.bind(settings.scaling).asProfilePreference() }
    val sharpeningPreference = remember(binder, settings) { binder.bind(settings.sharpening).asProfilePreference() }
    val preset by presetPreference.collectPreferenceAsState()
    val status by remember(catalog, store, upscalers, preset) {
        catalog.observePresetStatus(store, upscalers, preset)
    }.collectAsState(EnhancementPresetStatus.Off)

    var choosingPreset by rememberSaveable { mutableStateOf(false) }
    var choosingRow by rememberSaveable { mutableStateOf<String?>(null) }
    var retrying by rememberSaveable { mutableStateOf(false) }
    val chosen = when (val current = status) {
        is EnhancementPresetStatus.Models -> current.preset
        is EnhancementPresetStatus.CantRunHere -> current.preset
        else -> null
    }
    val rows = chosen?.choice?.group?.rows.orEmpty()
    val onSelect = { picked: String, approvals: List<ModelArtifactDownloadApproval> ->
        choosingPreset = false
        choosingRow = null
        presetPreference.set(picked)
        approvals.forEach(store::download)
    }
    if (choosingPreset || choosingRow != null) {
        val modelStates by remember(catalog, store) { catalog.observePresetModels(store) }.collectAsState(emptyMap())
        val row = rows.firstOrNull { it.id == choosingRow }
        if (chosen != null && row != null) {
            EnhancementOptionDialog(
                catalog = catalog,
                preset = chosen,
                row = row,
                modelStates = modelStates,
                onSelect = onSelect,
                onDismissRequest = { choosingRow = null },
            )
        } else if (choosingPreset) {
            EnhancementPresetDialog(
                catalog = catalog,
                work = work,
                upscalers = upscalers,
                modelStates = modelStates,
                selected = preset,
                onSelect = onSelect,
                onDismissRequest = { choosingPreset = false },
            )
        }
    }
    val failed = (status as? EnhancementPresetStatus.Models)?.takeIf { it.failure != null }
    if (retrying && failed != null) {
        ModelArtifactDownloadApprovalDialog(
            artifacts = failed.toDownload,
            purpose = MR.strings.models_enhance_pictures,
            onApprove = { approvals ->
                retrying = false
                approvals.forEach(store::download)
            },
            onDismiss = { retrying = false },
        )
    }

    return Preference.PreferenceGroup(
        title = title,
        enabled = enabled,
        preferenceItems = listOf(
            Preference.PreferenceItem.TextPreference(
                title = stringResource(MR.strings.pref_image_upscaling),
                subtitle = enhancementPresetSummary(status),
                storedPreference = presetPreference,
                // A failed download is retried from its row, as the download screens retry theirs
                onClick = { if (failed != null) retrying = true else choosingPreset = true },
            ),
        ) + rows.map { row ->
            Preference.PreferenceItem.TextPreference(
                title = stringResource(row.label),
                subtitle = chosen?.choice?.option(row)?.let { stringResource(it.label) },
                storedPreference = presetPreference,
                onClick = { choosingRow = row.id },
            )
        } + listOf(
            Preference.PreferenceItem.ListPreference(
                preference = scalingPreference,
                entries = ImageScaling.entries.associateWith { stringResource(it.titleRes) },
                title = stringResource(MR.strings.pref_image_scaling_filter),
                visible = filtersRun,
            ),
            Preference.PreferenceItem.SliderPreference(
                preference = sharpeningPreference,
                valueRange = PictureEnhancementSettings.SHARPENING_STEPS,
                title = stringResource(MR.strings.pref_image_sharpening),
                valueText = { if (it == 0) stringResource(MR.strings.off) else stringResource(MR.strings.percent, it) },
                visible = filtersRun,
            ),
            Preference.PreferenceItem.InfoPreference(title = info),
        ),
    )
}
