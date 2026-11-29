package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.settings.AnimeMarkerSkipMode
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingChipsRow
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** What the title does at its marked intro, recap, credits and preview. */
@Composable
internal fun VideoPlayerMarkerSkipRow(binding: ViewerSettingBinding<AnimeMarkerSkipMode>) {
    ViewerSettingChipsRow(
        title = stringResource(MR.strings.anime_marker_skip),
        binding = binding,
        values = AnimeMarkerSkipMode.entries,
        label = { mode ->
            stringResource(
                when (mode) {
                    AnimeMarkerSkipMode.BUTTON -> MR.strings.anime_marker_skip_button
                    AnimeMarkerSkipMode.COUNTDOWN -> MR.strings.anime_marker_skip_countdown
                    AnimeMarkerSkipMode.AUTOMATIC -> MR.strings.anime_marker_skip_automatic
                    AnimeMarkerSkipMode.OFF -> MR.strings.off
                },
            )
        },
    )
}
