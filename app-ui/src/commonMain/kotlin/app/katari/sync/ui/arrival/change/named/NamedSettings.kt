package app.katari.sync.ui.arrival.change.named

import app.katari.entry.interactions.media.EntryViewerSettingsFeature
import app.katari.image.enhancement.api.ImageEnhancementFeature
import app.katari.profiles.core.ProfileStore
import app.katari.translation.api.host.TranslationHostActions
import app.katari.tts.api.host.TtsHostActions
import dev.zacsweers.metro.Inject

/**
 * Every synced setting no Settings row stores, each named and told as the place that changes it does
 * ([NamedSetting]), and the synced settings this platform doesn't offer. Settings whose classes this module can't reach
 * are read through what their features expose. Built on first use, as the viewers' settings are.
 */
@Inject
class NamedSettings(
    private val profileStore: ProfileStore,
    private val viewerSettings: () -> EntryViewerSettingsFeature,
    private val tts: TtsHostActions,
    private val translation: TranslationHostActions,
    private val imageEnhancement: ImageEnhancementFeature,
) {
    private val all: List<NamedSetting> by lazy {
        appearanceNamedSettings +
            browseNamedSettings +
            libraryNamedSettings +
            statisticsNamedSettings +
            playerNamedSettings +
            readerNamedSettings(viewerSettings(), profileStore, imageEnhancement) +
            speechNamedSettings(tts, profileStore) +
            translationNamedSettings(translation, profileStore)
    }

    private val notOffered: Set<String> by lazy { readerSettingsNotOffered(viewerSettings(), profileStore) }

    internal fun of(key: String): NamedSetting? = all.firstOrNull { it.matches(key) }

    internal fun offers(key: String): Boolean = key !in notOffered
}
