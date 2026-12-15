package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.enhancement.api.preset.PlayerShaders
import app.katari.enhancement.ui.user.UserUpscalerPickerDialogs
import app.katari.enhancement.ui.user.rememberUserUpscalerPicker
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.ui.di.LocalAppUiGraph
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.enhancement.pictureEnhancementGroup
import eu.kanade.presentation.more.settings.screen.enhancement.user.UserModelsDialogs
import eu.kanade.presentation.more.settings.screen.enhancement.user.UserModelsViewModel
import eu.kanade.presentation.more.settings.screen.enhancement.user.userModelsGroup
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The upscaling, scaling filter and sharpening every series' videos start with in the player, and the user's shaders.
 */
class SettingsVideoEnhancementScreen : SearchableSettings() {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.video_enhancement_title

    @Composable
    override fun getPreferences(): List<Preference> {
        val catalog = LocalAppUiGraph.current.enhancementCatalog
        val player = viewerSurfaceSettings(AnimePlayerPreferences.PROVIDER_ID) as AnimePlayerPreferences
        val userModels = metroViewModel<UserModelsViewModel>()
        val models by userModels.upscalers.models.collectAsState()
        val adding by userModels.upscalers.adding.collectAsState()
        val modelPicker = rememberUserUpscalerPicker(userModels.upscalers, userModels.files)
        UserUpscalerPickerDialogs(modelPicker)
        UserModelsDialogs(userModels)
        return listOf(
            pictureEnhancementGroup(
                title = stringResource(MR.strings.video_enhancement_player_videos),
                info = stringResource(MR.strings.video_enhancement_player_videos_info),
                settings = player.pictureEnhancement,
                work = PlayerShaders::class,
                upscalers = userModels.upscalers,
                filtersRun = true,
            ),
            userModelsGroup(
                catalog = catalog,
                work = PlayerShaders::class,
                models = models,
                adding = adding,
                onOpen = userModels::open,
                onAdd = modelPicker::launch,
            ),
        )
    }
}
