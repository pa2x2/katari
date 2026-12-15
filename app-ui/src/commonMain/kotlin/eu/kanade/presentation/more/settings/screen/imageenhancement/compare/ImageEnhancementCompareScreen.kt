package eu.kanade.presentation.more.settings.screen.imageenhancement.compare

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import app.katari.core.image.draw.ImageScaling
import app.katari.core.image.draw.runtimeShadersSupported
import app.katari.enhancement.api.preset.ImageSteps
import app.katari.enhancement.api.provider.runs
import app.katari.enhancement.ui.compare.ImageCompare
import app.katari.enhancement.ui.preset.displayName
import app.katari.enhancement.ui.status.ImageEnhancementDisclosureDialog
import app.katari.enhancement.ui.status.ImageEnhancementStatusRow
import app.katari.enhancement.ui.user.UserUpscalerPickerDialogs
import app.katari.enhancement.ui.user.rememberUserUpscalerPicker
import app.katari.entry.interactions.reader.settings.titleRes
import app.katari.entry.interactions.settings.PictureEnhancementSettings
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Image
import app.katari.model.compute.ui.ModelComputeViewModel
import app.katari.model.compute.ui.modelComputeSummary
import app.katari.model.engine.compute.ModelComputeStatus
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.EmptyScreenAction
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.files.DocumentPickerRequest
import app.katari.presentation.kit.files.rememberDocumentPicker
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ChipsRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.SliderRow
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.theme.KatariTheme
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.util.Screen
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import kotlin.time.DurationUnit

/** A picture the user picks, before and after the upscaling, scaling filter and sharpening every series starts with. */
class ImageEnhancementCompareScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val model = metroViewModel<ImageEnhancementCompareViewModel>()
        val comparison by model.comparison.collectAsState()
        val messages = rememberScreenMessages()
        val picker =
            rememberDocumentPicker(DocumentPickerRequest.PickImage) { pick -> pick?.let { model.pick(it.uri) } }
        val chooseImage = { if (!picker.launch()) messages.show(MR.strings.file_picker_error) }
        val modelPicker = rememberUserUpscalerPicker(model.userUpscalers, model.files)
        UserUpscalerPickerDialogs(modelPicker)
        ImageEnhancementDisclosureDialog(model.holds)

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.image_enhancement_compare),
                    navigateUp = navigator::pop,
                    actions = {
                        AppBarActions(
                            listOf(
                                AppBar.Action(
                                    title = stringResource(MR.strings.action_choose_image),
                                    icon = MaterialSymbols.Rounded.Image,
                                    onClick = chooseImage,
                                ),
                            ),
                        )
                    },
                )
            },
        ) { contentPadding ->
            val shown = comparison
            when {
                shown == null -> EmptyScreen(
                    stringRes = MR.strings.image_enhancement_compare_summary,
                    modifier = Modifier.padding(contentPadding),
                    actions = listOf(
                        EmptyScreenAction(MR.strings.action_choose_image, MaterialSymbols.Rounded.Image, chooseImage),
                    ),
                )
                else -> RowList(contentPadding = contentPadding) {
                    item(key = "picture") {
                        ComparedPicture(
                            model = model,
                            comparison = shown,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = KatariTheme.spacing.m),
                        )
                    }
                    comparisonChoices(model, shown, onAddModel = modelPicker::launch)
                }
            }
        }
    }
}

@Composable
private fun ComparedPicture(
    model: ImageEnhancementCompareViewModel,
    comparison: ImageComparison,
    modifier: Modifier = Modifier,
) {
    val scaling by model.scaling.collectAsState()
    val filter = remember(scaling) { scaling.filter() }
    val sharpening by model.sharpening.collectAsState()
    ImageCompare(
        before = comparison.before,
        after = (comparison.outcome as? ImageComparison.Outcome.Enhanced)?.after ?: comparison.before,
        afterFilter = filter,
        sharpening = if (runtimeShadersSupported) sharpening / 100f else 0f,
        modifier = modifier,
    )
}

private fun LazyListScope.comparisonChoices(
    model: ImageEnhancementCompareViewModel,
    comparison: ImageComparison,
    onAddModel: () -> Unit,
) {
    item(key = "upscaling") { UpscalingChoice(model, comparison) }
    item(key = "status") {
        val status by model.status.collectAsState()
        val hold by model.holds.hold.collectAsState()
        val scope = rememberCoroutineScope()
        ImageEnhancementStatusRow(
            status = status,
            enhancing = if (comparison.outcome == ImageComparison.Outcome.Enhancing) {
                stringResource(MR.strings.image_enhancement_enhancing_picture)
            } else {
                null
            },
            onDownload = model::download,
            onAddModel = onAddModel,
            onSetUp = { scope.launch { model.catalog.openServerSetup(it) } },
            hold = hold,
            onResolve = model.holds::resolve,
        )
    }
    if (runtimeShadersSupported) {
        item(key = "scaling") { ScalingChoice(model) }
        item(key = "sharpening") { SharpeningChoice(model) }
    }
}

@Composable
private fun UpscalingChoice(model: ImageEnhancementCompareViewModel, comparison: ImageComparison) {
    val catalog = model.catalog
    val all by catalog.presets.collectAsState()
    val presets = remember(all) { all.filter { it.work is ImageSteps && catalog.runs(it) } }
    val selected by model.preset.collectAsState()
    val compute by metroViewModel<ModelComputeViewModel>().status.collectAsState()
    val onServer = remember(all, selected) {
        all.firstOrNull { it.id.value == selected }
            ?.let { preset -> catalog.providers.firstOrNull { it.id == preset.provider } }
            ?.usesNetwork == true
    }
    ChipsRow(
        title = stringResource(MR.strings.pref_image_upscaling),
        supportingText = outcomeSummary(comparison.outcome, compute.takeUnless { onServer }),
        setting = model.preset,
    ) {
        FilterChip(
            label = stringResource(MR.strings.off),
            selected = selected.isEmpty(),
            onClick = { model.preset.set("") },
        )
        presets.forEach { preset ->
            FilterChip(
                label = preset.displayName(),
                selected = selected == preset.id.value,
                onClick = { model.preset.set(preset.id.value) },
            )
        }
    }
}

/** How long enhancing took and where on this device [compute] ran the model, or why it failed. */
@Composable
private fun outcomeSummary(outcome: ImageComparison.Outcome, compute: ModelComputeStatus?): String? = when (outcome) {
    is ImageComparison.Outcome.Enhanced -> outcome.took?.let { took ->
        listOfNotNull(
            stringResource(MR.strings.duration_seconds_tenths, took.toDouble(DurationUnit.SECONDS)),
            compute?.let { modelComputeSummary(it) },
        ).joinToString(" · ")
    }
    is ImageComparison.Outcome.Failed ->
        outcome.message
            ?.let { stringResource(MR.strings.name_value, stringResource(MR.strings.image_enhancement_failed), it) }
            ?: stringResource(MR.strings.image_enhancement_failed)
    ImageComparison.Outcome.Original, ImageComparison.Outcome.Enhancing -> null
}

@Composable
private fun ScalingChoice(model: ImageEnhancementCompareViewModel) {
    val selected by model.scaling.collectAsState()
    ChipsRow(title = stringResource(MR.strings.pref_image_scaling_filter), setting = model.scaling) {
        ImageScaling.entries.forEach { scaling ->
            FilterChip(
                label = stringResource(scaling.titleRes),
                selected = selected == scaling,
                onClick = { model.scaling.set(scaling) },
            )
        }
    }
}

@Composable
private fun SharpeningChoice(model: ImageEnhancementCompareViewModel) {
    val sharpening by model.sharpening.collectAsState()
    RowGroup {
        row {
            SliderRow(
                title = stringResource(MR.strings.pref_image_sharpening),
                value = sharpening,
                valueRange = PictureEnhancementSettings.SHARPENING_STEPS,
                steps = PictureEnhancementSettings.SHARPENING_STEPS.count() - 2,
                valueText = if (sharpening == 0) {
                    stringResource(MR.strings.off)
                } else {
                    stringResource(MR.strings.percent, sharpening)
                },
                onValueChange = model.sharpening::set,
                setting = model.sharpening,
            )
        }
    }
}
