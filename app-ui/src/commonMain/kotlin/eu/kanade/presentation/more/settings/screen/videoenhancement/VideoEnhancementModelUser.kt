package eu.kanade.presentation.more.settings.screen.videoenhancement

import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.preset.PlayerShaders
import app.katari.entry.interactions.media.EntryViewerSettingsFeature
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.model.artifacts.ui.usage.ModelArtifactUser
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import eu.kanade.presentation.more.settings.screen.enhancement.EnhancementModelUser
import tachiyomi.i18n.*

@Inject
@ContributesIntoSet(AppScope::class)
class VideoEnhancementModelUser(
    catalog: EnhancementCatalog,
    viewerSettings: () -> EntryViewerSettingsFeature,
) : ModelArtifactUser by EnhancementModelUser(
    catalog,
    viewerSettings,
    work = PlayerShaders::class,
    settingsOf = { (it as? AnimePlayerPreferences)?.pictureEnhancement },
    deleteMessage = MR.strings.video_enhancement_models_delete_message,
)
