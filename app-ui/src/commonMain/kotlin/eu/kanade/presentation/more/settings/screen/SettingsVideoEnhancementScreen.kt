package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import app.katari.enhancement.api.preset.PlayerShaders
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.enhancement.pictureEnhancementGroup
import eu.kanade.presentation.more.settings.screen.imageenhancement.user.UserModelsViewModel
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The upscaling, scaling filter and sharpening every series' videos start with in the player. */
class SettingsVideoEnhancementScreen : SearchableSettings() {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.video_enhancement_title

    @Composable
    override fun getPreferences(): List<Preference> {
        val player = viewerSurfaceSettings(AnimePlayerPreferences.PROVIDER_ID) as AnimePlayerPreferences
        val userModels = metroViewModel<UserModelsViewModel>()
        return listOf(
            pictureEnhancementGroup(
                title = stringResource(MR.strings.video_enhancement_player_videos),
                info = stringResource(MR.strings.video_enhancement_player_videos_info),
                settings = player.pictureEnhancement,
                work = PlayerShaders::class,
                upscalers = userModels.upscalers,
                filtersRun = true,
            ),
        )
    }
}
