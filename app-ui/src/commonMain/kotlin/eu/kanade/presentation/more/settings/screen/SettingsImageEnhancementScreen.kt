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
import app.katari.core.image.draw.runtimeShadersSupported
import app.katari.enhancement.api.preset.ImageSteps
import app.katari.enhancement.ui.user.UserUpscalerPickerDialogs
import app.katari.enhancement.ui.user.rememberUserUpscalerPicker
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.model.artifacts.ui.usage.observeStoredModels
import app.katari.model.compute.ui.ModelComputeDialog
import app.katari.model.compute.ui.ModelComputeViewModel
import app.katari.model.compute.ui.modelComputeSummary
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.enhancement.pictureEnhancementGroup
import eu.kanade.presentation.more.settings.screen.enhancement.user.UserModelsDialogs
import eu.kanade.presentation.more.settings.screen.enhancement.user.UserModelsViewModel
import eu.kanade.presentation.more.settings.screen.enhancement.user.userModelsGroup
import eu.kanade.presentation.more.settings.screen.imageenhancement.compare.ImageEnhancementCompareScreen
import eu.kanade.presentation.more.settings.screen.imageenhancement.server.serversGroup
import eu.kanade.presentation.more.settings.screen.models.ModelArtifactStorageScreen
import eu.kanade.presentation.more.settings.screen.models.onDeviceModelsGroup
import eu.kanade.presentation.more.settings.screen.models.storedModelsSummary
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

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
        val catalog = graph.enhancementCatalog
        val store = graph.modelArtifactStore
        val display = (viewerSurfaceSettings(MangaReaderSettings.PROVIDER_ID) as MangaReaderSettings).display
        val userModels = metroViewModel<UserModelsViewModel>()
        val stored by remember(store, graph) { store.observeStoredModels(graph.modelArtifactUsers) }
            .collectAsState(null)
        val compute = metroViewModel<ModelComputeViewModel>()
        val computeStatus by compute.status.collectAsState()
        val models by userModels.upscalers.models.collectAsState()
        val adding by userModels.upscalers.adding.collectAsState()
        val servers by catalog.servers.collectAsState(emptyList())
        val scope = rememberCoroutineScope()
        val modelPicker = rememberUserUpscalerPicker(userModels.upscalers, userModels.files)
        UserUpscalerPickerDialogs(modelPicker)
        UserModelsDialogs(userModels)

        var choosingCompute by rememberSaveable { mutableStateOf(false) }
        if (choosingCompute) ModelComputeDialog(onDismissRequest = { choosingCompute = false }, model = compute)

        return listOf(
            pictureEnhancementGroup(
                title = stringResource(MR.strings.image_enhancement_reader_pages),
                info = stringResource(MR.strings.image_enhancement_reader_pages_info),
                settings = display.pictureEnhancement,
                work = ImageSteps::class,
                upscalers = userModels.upscalers,
                filtersRun = runtimeShadersSupported,
            ),
            userModelsGroup(
                catalog = catalog,
                work = ImageSteps::class,
                models = models,
                adding = adding,
                onOpen = userModels::open,
                onAdd = modelPicker::launch,
            ),
            serversGroup(
                servers = servers,
                onOpen = { server -> scope.launch { catalog.openServerSetup(server.provider.id) } },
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
