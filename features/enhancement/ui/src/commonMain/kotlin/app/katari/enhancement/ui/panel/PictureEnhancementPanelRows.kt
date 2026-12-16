package app.katari.enhancement.ui.panel

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import app.katari.core.image.draw.ImageScaling
import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.preset.EnhancementOptionRow
import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.EnhancementWork
import app.katari.enhancement.api.preset.runsHere
import app.katari.enhancement.api.preset.withOption
import app.katari.enhancement.api.provider.unavailableReason
import app.katari.enhancement.ui.preset.EnhancementPresetStatus
import app.katari.enhancement.ui.preset.listed
import app.katari.enhancement.ui.preset.listedName
import app.katari.enhancement.ui.preset.listedUnavailableReason
import app.katari.entry.interactions.reader.settings.titleRes
import app.katari.entry.interactions.settings.PictureEnhancementBindings
import app.katari.entry.interactions.settings.PictureEnhancementSettings
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingChipsRow
import app.katari.entry.viewer.settings.updateEntry
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.SliderRow
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.reflect.KClass

/**
 * A series' picture enhancement among a viewer's settings, where each pick is the series' own: its upscaling from the
 * presets of the [work] kind this build offers, a group listed once with a row of chips for each of its options, then
 * [statusRows], then the scaling filter and sharpening where [filtersRun]. A preset or option this device can't run is
 * greyed out, as is a preset the [status] names that this device lacks, which keeps its chip while chosen.
 * [unavailable] is why the viewer can't enhance its pictures now, which shows under the upscaling and greys out every
 * choice but Off, Standard scaling and the sharpening. [modifier] is the upscaling's, for a panel that scrolls to it.
 */
@Composable
fun PictureEnhancementPanelRows(
    catalog: EnhancementCatalog,
    work: KClass<out EnhancementWork>,
    settings: PictureEnhancementBindings,
    status: EnhancementPresetStatus,
    filtersRun: Boolean,
    statusRows: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    unavailable: String? = null,
) {
    val all by catalog.presets.collectAsState()
    val presets = remember(all, work) {
        all.filter { work.isInstance(it.work) && catalog.unavailableReason(it.provider) == null }
    }
    val selected = settings.preset.state.collectAsState().value.effectiveValue
    val chosen = presets.firstOrNull { it.id.value == selected }
    val missing = (status as? EnhancementPresetStatus.Unavailable)?.takeIf { it.missing != null }
    val greyed = presets.filter { catalog.listedUnavailableReason(it) != null }.map { it.id.value }.toSet() +
        setOfNotNull(missing?.preset)
    val off = stringResource(MR.strings.off)
    Column(modifier) {
        ViewerSettingChipsRow(
            title = stringResource(MR.strings.pref_image_upscaling),
            binding = settings.preset,
            values = listOf("") + presets.listed(selected).map { it.id.value } + listOfNotNull(missing?.preset),
            label = { id ->
                presets.firstOrNull { it.id.value == id }?.listedName()
                    ?: missing?.missing?.name?.takeIf { id == missing.preset }
                    ?: off
            },
            supportingText = unavailable,
            enabled = { id -> id.isEmpty() || (unavailable == null && id !in greyed) },
        )
        chosen?.choice?.group?.rows?.forEach { row ->
            PresetOptionChips(settings, chosen, row, presets, enabled = unavailable == null)
        }
        statusRows()
    }
    if (filtersRun) {
        RowGroupGap()
        ViewerSettingChipsRow(
            title = stringResource(MR.strings.pref_image_scaling_filter),
            binding = settings.scaling,
            values = ImageScaling.entries,
            label = { stringResource(it.titleRes) },
            enabled = { it == ImageScaling.STANDARD || unavailable == null },
        )
        SharpeningSlider(settings, enabled = unavailable == null)
    }
}

/**
 * The options of [chosen]'s group in [row], each picking the preset that takes it and keeps the other rows' options;
 * one whose preset can't run here is greyed out.
 */
@Composable
private fun PresetOptionChips(
    settings: PictureEnhancementBindings,
    chosen: EnhancementPreset,
    row: EnhancementOptionRow,
    presets: List<EnhancementPreset>,
    enabled: Boolean,
) {
    val byId = row.options.mapNotNull { option ->
        chosen.withOption(row, option, presets)?.let { it.id.value to (it to option) }
    }
        .toMap()
    ViewerSettingChipsRow(
        title = stringResource(row.label),
        binding = settings.preset,
        values = byId.keys.toList(),
        label = { stringResource(byId.getValue(it).second.label) },
        supportingText = chosen.choice?.option(row)?.description?.let { stringResource(it) },
        enabled = { enabled && byId.getValue(it).first.work.runsHere },
    )
}

@Composable
private fun SharpeningSlider(settings: PictureEnhancementBindings, enabled: Boolean) {
    val scope = rememberCoroutineScope()
    val sharpening by settings.sharpening.state.collectAsState()
    RowGroup {
        row {
            SliderRow(
                title = stringResource(MR.strings.pref_image_sharpening),
                value = sharpening.effectiveValue,
                valueRange = PictureEnhancementSettings.SHARPENING_STEPS,
                steps = PictureEnhancementSettings.SHARPENING_STEPS.count() - 2,
                valueText = if (sharpening.effectiveValue == 0) {
                    stringResource(MR.strings.off)
                } else {
                    stringResource(MR.strings.percent, sharpening.effectiveValue)
                },
                onValueChange = { value -> scope.launch { settings.sharpening.updateEntry(value) } },
                setting = settings.sharpening.definition.profilePreference,
                enabled = enabled,
            )
        }
    }
}
