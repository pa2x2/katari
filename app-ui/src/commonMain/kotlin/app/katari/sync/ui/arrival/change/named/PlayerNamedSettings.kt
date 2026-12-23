package app.katari.sync.ui.arrival.change.named

import app.katari.enhancement.api.EnhancementCatalog
import app.katari.entry.interactions.player.tools.PlayerTool
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.language.api.name.displayName
import app.katari.subtitlesearch.api.preference.SubtitleSearchPreferences
import tachiyomi.i18n.*

/**
 * The player's settings that no Settings row names by itself: the time label switches to the time left, the default
 * subtitle look's page keeps subtitles in the picture, dialogs pick the upscaling and the languages online subtitles are
 * searched in, and the player arranges its tools on its own bars.
 */
internal fun playerNamedSettings(enhancement: EnhancementCatalog) = listOf(
    switchSetting(MR.strings.anime_playback_show_remaining_time) { AnimePlayerPreferences(it).showsRemainingTime }
        .changedAt(MR.strings.sync_setting_place_player),
    switchSetting(MR.strings.sync_setting_subtitles_in_picture) { AnimePlayerPreferences(it).subtitlesInPicture }
        .changedAt(MR.strings.pref_anime_default_subtitle_look),
    orderSetting(MR.strings.sync_setting_subtitle_search_languages, { SubtitleSearchPreferences(it).languages }) {
        it.displayName()
    },
    upscalingSetting({ AnimePlayerPreferences(it).pictureEnhancement.preset.profilePreference }, enhancement),
    toolLayoutSetting(MR.strings.player, { AnimePlayerPreferences(it).toolLayout }, PlayerTool::title)
        .changedAt(MR.strings.sync_setting_place_player),
)
