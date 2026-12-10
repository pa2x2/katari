package app.katari.sync.ui.arrival.change.named

import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.language.api.name.displayName
import app.katari.subtitlesearch.api.preference.SubtitleSearchPreferences
import tachiyomi.i18n.*

/**
 * The player's settings it changes itself: the time label switches to the time left, the subtitle editor's placement,
 * the languages online subtitles are searched in, which a dialog picks rather than a row.
 */
internal val playerNamedSettings = listOf(
    switchSetting(MR.strings.anime_playback_show_remaining_time) { AnimePlayerPreferences(it).showsRemainingTime },
    switchSetting(MR.strings.sync_setting_subtitles_in_picture) { AnimePlayerPreferences(it).subtitlesInPicture },
    orderSetting(MR.strings.sync_setting_subtitle_search_languages, { SubtitleSearchPreferences(it).languages }) {
        it.displayName()
    },
)
