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
import app.katari.icons.materialsymbols.roundedfilled.Pause
import app.katari.icons.materialsymbols.roundedfilled.PlayArrow
import app.katari.icons.materialsymbols.roundedfilled.SkipNext
import app.katari.icons.materialsymbols.roundedfilled.SkipPrevious
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.button.IconButtonSize
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.navigation.ViewerPanel
import app.katari.presentation.kit.navigation.ViewerPanelEdge
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerShortcuts
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The player's bottom panel. By touch it is laid out like the readers': the previous and next episode around where
 * playback is, its [timeline] and [duration], over the [tools]. Under a mouse ([playback] given) it is a desktop
 * player's bar: where playback is, the timeline and the duration on one row, over the tools led by the previous
 * episode, Play or Pause and the next episode. A missing previous or next episode drops its button, and both are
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
    /** Play or Pause in the bar, where a mouse drives the player; null by touch, whose Play is the picture's own. */
    playback: (@Composable () -> Unit)?,
    position: @Composable () -> Unit,
    timeline: @Composable (Modifier) -> Unit,
    duration: String,
    /** The tools, given what leads them: the episode and playback buttons under a mouse, null by touch. */
    tools: @Composable (transport: (@Composable () -> Unit)?) -> Unit,
    onPanelHeightChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val previous: @Composable () -> Unit = {
        if (hasPreviousEpisode) {
            EpisodeButton(previous = true, enabled = episodeNavigationEnabled, onClick = onPreviousEpisode)
        }
    }
    val next: @Composable () -> Unit = {
        if (hasNextEpisode) {
            EpisodeButton(previous = false, enabled = episodeNavigationEnabled, onClick = onNextEpisode)
        }
    }
    ViewerPanel(edge = ViewerPanelEdge.Bottom, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { onPanelHeightChange(it.height) }
                .padding(KatariTheme.spacing.xs),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (playback == null) previous()
                position()
                timeline(Modifier.weight(1f))
                Text(
                    text = duration,
                    role = TextRole.Label,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = KatariTheme.spacing.s),
                )
                if (playback == null) next()
            }
            tools(
                playback?.let {
                    {
                        previous()
                        playback()
                        next()
                    }
                },
            )
        }
    }
}

@Composable
private fun EpisodeButton(previous: Boolean, enabled: Boolean, onClick: () -> Unit) {
    IconButton(
        icon = if (previous) MaterialSymbols.RoundedFilled.SkipPrevious else MaterialSymbols.RoundedFilled.SkipNext,
        contentDescription = stringResource(
            if (previous) MR.strings.anime_playback_previous_episode else MR.strings.anime_playback_next_episode,
        ),
        onClick = onClick,
        modifier = Modifier.mediaControl(),
        enabled = enabled,
        size = IconButtonSize.Large,
        shortcut = if (previous) VideoPlayerShortcuts.PreviousEpisode else VideoPlayerShortcuts.NextEpisode,
    )
}

/** Play, or Pause while [meansToPlay], in the bar a mouse drives. */
@Composable
internal fun VideoPlayerBarPlayback(meansToPlay: Boolean, onTogglePlayback: () -> Unit) {
    IconButton(
        icon = if (meansToPlay) MaterialSymbols.RoundedFilled.Pause else MaterialSymbols.RoundedFilled.PlayArrow,
        contentDescription = stringResource(if (meansToPlay) MR.strings.action_pause else MR.strings.action_play),
        onClick = onTogglePlayback,
        modifier = Modifier.mediaControl(),
        size = IconButtonSize.Large,
        shortcut = VideoPlayerShortcuts.PlayPause,
    )
}
