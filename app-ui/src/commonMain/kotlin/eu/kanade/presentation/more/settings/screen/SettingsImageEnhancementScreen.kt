package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.core.image.draw.ImageScaling
import app.katari.core.image.draw.runtimeShadersSupported
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.reader.settings.titleRes
import app.katari.entry.viewer.settings.asProfilePreference
import app.katari.image.enhancement.ui.preset.ImageEnhancementPresetDialog
import app.katari.image.enhancement.ui.preset.ImageEnhancementPresetStatus
import app.katari.image.enhancement.ui.preset.imageEnhancementPresetSummary
import app.katari.image.enhancement.ui.preset.observePresetModels
import app.katari.image.enhancement.ui.preset.observePresetStatus
import app.katari.image.enhancement.ui.user.UserUpscalerPickerDialogs
import app.katari.image.enhancement.ui.user.rememberUserUpscalerPicker
import app.katari.model.artifacts.ui.approval.ModelArtifactDownloadApprovalDialog
import app.katari.model.artifacts.ui.usage.observeStoredModels
import app.katari.model.compute.ui.ModelComputeDialog
import app.katari.model.compute.ui.ModelComputeViewModel
import app.katari.model.compute.ui.modelComputeSummary
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.imageenhancement.compare.ImageEnhancementCompareScreen
import eu.kanade.presentation.more.settings.screen.imageenhancement.server.serversGroup
import eu.kanade.presentation.more.settings.screen.imageenhancement.user.UserModelsDialogs
import eu.kanade.presentation.more.settings.screen.imageenhancement.user.UserModelsViewModel
import eu.kanade.presentation.more.settings.screen.imageenhancement.user.userModelsGroup
import eu.kanade.presentation.more.settings.screen.models.ModelArtifactStorageScreen
import eu.kanade.presentation.more.settings.screen.models.onDeviceModelsGroup
import eu.kanade.presentation.more.settings.screen.models.storedModelsSummary
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState as collectPreferenceAsState

/**
 * The upscaling, scaling filter and sharpening every series starts with, the models the user added, the servers that
 * upscale, and the models upscaling downloads.
 */
class SettingsImageEnhancementScreen : SearchableSettings() {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.image_enhancement_title

    @Composable
    override fun getPreferences(): List<Preference> {
        val navigator = LocalNavigator.currentOrThrow
        val graph = LocalAppUiGraph.current
        val feature = graph.imageEnhancementFeature
        val store = graph.modelArtifactStore
        val binder = graph.viewerSettingBinder
        val display = (viewerSurfaceSettings(MangaReaderSettings.PROVIDER_ID) as MangaReaderSettings).display
        val presetPreference = remember(binder, display) {
            binder.bind(display.imageEnhancementPreset).asProfilePreference()
        }
        val scalingPreference = remember(binder, display) { binder.bind(display.imageScaling).asProfilePreference() }
        val sharpeningPreference = remember(binder, display) {
            binder.bind(display.imageSharpening).asProfilePreference()
        }
        val preset by presetPreference.collectPreferenceAsState()
        val userModels = metroViewModel<UserModelsViewModel>()
        val status by remember(feature, store, userModels, preset) {
            feature.observePresetStatus(store, userModels.upscalers, preset)
        }.collectAsState(ImageEnhancementPresetStatus.Off)
        val stored by remember(store, graph) { store.observeStoredModels(graph.modelArtifactUsers) }
            .collectAsState(null)
        val compute = metroViewModel<ModelComputeViewModel>()
        val computeStatus by compute.status.collectAsState()
        val models by userModels.upscalers.models.collectAsState()
        val adding by userModels.upscalers.adding.collectAsState()
        val servers by feature.servers.collectAsState(emptyList())
        val scope = rememberCoroutineScope()
        val modelPicker = rememberUserUpscalerPicker(userModels.upscalers, userModels.files)
        UserUpscalerPickerDialogs(modelPicker)
        UserModelsDialogs(userModels)

        var choosingPreset by rememberSaveable { mutableStateOf(false) }
        var retrying by rememberSaveable { mutableStateOf(false) }
        var choosingCompute by rememberSaveable { mutableStateOf(false) }
        if (choosingPreset) {
            val modelStates by remember(feature, store) {
                feature.observePresetModels(store)
            }.collectAsState(emptyMap())
            ImageEnhancementPresetDialog(
                feature = feature,
                upscalers = userModels.upscalers,
                modelStates = modelStates,
                selected = preset,
                onSelect = { picked, approvals ->
                    choosingPreset = false
                    presetPreference.set(picked)
                    approvals.forEach(store::download)
                },
                onDismissRequest = { choosingPreset = false },
            )
        }
        val failed = (status as? ImageEnhancementPresetStatus.Models)?.takeIf { it.failure != null }
        if (retrying && failed != null) {
            ModelArtifactDownloadApprovalDialog(
                artifacts = failed.toDownload,
                onApprove = { approvals ->
                    retrying = false
                    approvals.forEach(store::download)
                },
                onDismiss = { retrying = false },
            )
        }
        if (choosingCompute) ModelComputeDialog(onDismissRequest = { choosingCompute = false }, model = compute)

        return listOf(
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.image_enhancement_reader_pages),
                preferenceItems = listOf(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.pref_image_upscaling),
                        subtitle = imageEnhancementPresetSummary(status),
                        storedPreference = presetPreference,
                        // A failed download is retried from its row, as the download screens retry theirs
                        onClick = { if (failed != null) retrying = true else choosingPreset = true },
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = scalingPreference,
                        entries = ImageScaling.entries.associateWith { stringResource(it.titleRes) },
                        title = stringResource(MR.strings.pref_image_scaling_filter),
                        visible = runtimeShadersSupported,
                    ),
                    Preference.PreferenceItem.SliderPreference(
                        preference = sharpeningPreference,
                        valueRange = MangaReaderSettings.IMAGE_SHARPENING_STEPS,
                        title = stringResource(MR.strings.pref_image_sharpening),
                        valueText = {
                            if (it == 0) stringResource(MR.strings.off) else stringResource(MR.strings.percent, it)
                        },
                        visible = runtimeShadersSupported,
                    ),
                    Preference.PreferenceItem.InfoPreference(
                        title = stringResource(MR.strings.image_enhancement_reader_pages_info),
                    ),
                ),
            ),
            userModelsGroup(
                models = models,
                adding = adding,
                onOpen = userModels::open,
                onAdd = modelPicker::launch,
            ),
            serversGroup(
                servers = servers,
                onOpen = { server -> scope.launch { feature.openServerSetup(server.provider.id) } },
            ),
            onDeviceModelsGroup(
                compute = computeStatus?.let { modelComputeSummary(it) },
                storage = storedModelsSummary(stored),
                onChooseCompute = { choosingCompute = true },
                onOpenModels = { navigator.push(ModelArtifactStorageScreen()) },
            ),
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.settings_try_it),
                preferenceItems = listOf(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.image_enhancement_compare),
                        subtitle = stringResource(MR.strings.image_enhancement_compare_summary),
                        opensPage = true,
                        onClick = { navigator.push(ImageEnhancementCompareScreen()) },
                    ),
                ),
            ),
        )
    }
}
