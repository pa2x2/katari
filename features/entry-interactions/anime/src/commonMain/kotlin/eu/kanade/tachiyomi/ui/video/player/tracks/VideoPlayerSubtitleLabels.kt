package eu.kanade.tachiyomi.ui.video.player.tracks

import androidx.compose.runtime.Composable
import app.katari.language.api.name.displayName
import app.katari.language.api.tag.LanguageTag
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerSubtitleSelection
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** What the subtitle is called in the player: its own label, else its language, such as "English (Forced)". */
@Composable
internal fun VideoPlayerSubtitleSelection.label(): String = when (this) {
    VideoPlayerSubtitleSelection.None, VideoPlayerSubtitleSelection.Default ->
        stringResource(MR.strings.anime_playback_subtitles_off)
    is VideoPlayerSubtitleSelection.External -> subtitleName(subtitle.label, subtitle.language)
    is VideoPlayerSubtitleSelection.Embedded -> {
        val name = subtitleName(label, language)
        val default = stringResource(MR.strings.anime_playback_subtitle_track_default).takeIf { isDefault }
        val forced = stringResource(MR.strings.anime_playback_subtitle_track_forced).takeIf { isForced }
        val note = if (default != null && forced != null) {
            stringResource(MR.strings.list_pair, default, forced)
        } else {
            default ?: forced
        }
        if (note == null) name else stringResource(MR.strings.name_with_note, name, note)
    }
}

@Composable
private fun subtitleName(label: String?, language: String?): String =
    label?.takeIf(String::isNotBlank)
        ?: language?.takeIf(String::isNotBlank)?.let { LanguageTag.parse(it)?.displayName() ?: it }
        ?: stringResource(MR.strings.pref_anime_subtitles)
