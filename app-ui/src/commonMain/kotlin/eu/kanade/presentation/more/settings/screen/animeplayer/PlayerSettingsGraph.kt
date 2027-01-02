package eu.kanade.presentation.more.settings.screen.animeplayer

import app.katari.entry.interactions.settings.AnimePlayerDevicePreferences
import app.katari.entry.interactions.settings.DefaultSubtitleLookPage
import app.katari.subtitlesearch.api.SubtitleSearch
import dev.zacsweers.metro.OptionalBinding

/** Graph entry points of the anime player settings, beyond the settings its surface provides. */
interface PlayerSettingsGraph {
    val animePlayerDevicePreferences: AnimePlayerDevicePreferences
    val defaultSubtitleLookPage: DefaultSubtitleLookPage
    val subtitleSearch: SubtitleSearch

    @OptionalBinding
    val playerEngineAddon: PlayerEngineAddon? get() = null
}
