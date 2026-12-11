package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import app.katari.entry.viewer.chrome.ui.pointer.mediaControl
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.roundedfilled.SkipNext
import app.katari.icons.materialsymbols.roundedfilled.SkipPrevious
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.button.IconButtonSize
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.navigation.ViewerPanel
import app.katari.presentation.kit.navigation.ViewerPanelEdge
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerShortcuts
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The player's bottom panel, laid out like the readers': the previous and next episode around where playback is, its
 * [timeline] and [duration], over the [tools]. A missing previous or next episode drops its button, and both are
 * dimmed while [episodeNavigationEnabled] is false (another episode is opening). [onPanelHeightChange] gets the
 * panel's height in pixels as it is laid out, for what sits on it.
 */
@Composable
internal fun VideoPlayerBottomPanel(
    hasPreviousEpisode: Boolean,
    hasNextEpisode: Boolean,
    episodeNavigationEnabled: Boolean,
    onPreviousEpisode: () -> Unit,
    onNextEpisode: () -> Unit,
    position: @Composable () -> Unit,
    timeline: @Composable (Modifier) -> Unit,
    duration: String,
    tools: @Composable () -> Unit,
    onPanelHeightChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    ViewerPanel(edge = ViewerPanelEdge.Bottom, modifier = modifier, media = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { onPanelHeightChange(it.height) }
                .padding(KatariTheme.spacing.xs),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (hasPreviousEpisode) {
                    IconButton(
                        icon = MaterialSymbols.RoundedFilled.SkipPrevious,
                        contentDescription = stringResource(MR.strings.anime_playback_previous_episode),
                        onClick = onPreviousEpisode,
                        modifier = Modifier.mediaControl(),
                        enabled = episodeNavigationEnabled,
                        size = IconButtonSize.Large,
                        tone = ContentTone.OnMedia,
                        shortcut = VideoPlayerShortcuts.PreviousEpisode,
                    )
                }
                position()
                timeline(Modifier.weight(1f))
                Text(
                    text = duration,
                    role = TextRole.Label,
                    tone = ContentTone.OnMedia,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = KatariTheme.spacing.s),
                )
                if (hasNextEpisode) {
                    IconButton(
                        icon = MaterialSymbols.RoundedFilled.SkipNext,
                        contentDescription = stringResource(MR.strings.anime_playback_next_episode),
                        onClick = onNextEpisode,
                        modifier = Modifier.mediaControl(),
                        enabled = episodeNavigationEnabled,
                        size = IconButtonSize.Large,
                        tone = ContentTone.OnMedia,
                        shortcut = VideoPlayerShortcuts.NextEpisode,
                    )
                }
            }
            tools()
        }
    }
}
