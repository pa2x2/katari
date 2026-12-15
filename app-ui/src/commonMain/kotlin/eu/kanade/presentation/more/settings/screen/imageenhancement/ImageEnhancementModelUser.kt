package eu.kanade.presentation.more.settings.screen.imageenhancement

import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.preset.ImageSteps
import app.katari.entry.interactions.media.EntryViewerSettingsFeature
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.model.artifacts.ui.usage.ModelArtifactUser
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import eu.kanade.presentation.more.settings.screen.enhancement.EnhancementModelUser
import tachiyomi.i18n.*

@Inject
@ContributesIntoSet(AppScope::class)
class ImageEnhancementModelUser(
    catalog: EnhancementCatalog,
    viewerSettings: () -> EntryViewerSettingsFeature,
) : ModelArtifactUser by EnhancementModelUser(
    catalog,
    viewerSettings,
    work = ImageSteps::class,
    settingsOf = { (it as? MangaReaderSettings)?.display?.pictureEnhancement },
    deleteMessage = MR.strings.image_enhancement_models_delete_message,
)
