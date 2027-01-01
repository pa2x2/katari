package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Forward10
import app.katari.icons.materialsymbols.rounded.Forward30
import app.katari.icons.materialsymbols.rounded.Forward5
import app.katari.icons.materialsymbols.rounded.Replay10
import app.katari.icons.materialsymbols.rounded.Replay30
import app.katari.icons.materialsymbols.rounded.Replay5
import app.katari.icons.materialsymbols.roundedfilled.Pause
import app.katari.icons.materialsymbols.roundedfilled.PlayArrow
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.control.MediaDirection
import app.katari.presentation.kit.focus.firstKeyLandsHere
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.surface.OverlayPill
import app.katari.presentation.kit.surface.OverlayStyle
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerShortcuts
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun VideoPlayerCenterControls(
    meansToPlay: Boolean,
    isLoading: Boolean,
    seekStepSeconds: Int,
    onSeekBackward: () -> Unit,
    onTogglePlayback: () -> Unit,
    onSeekForward: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizes = KatariTheme.sizes
    MediaDirection {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xxl, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val seekBackward =
                pluralStringResource(MR.plurals.anime_playback_seek_backward, seekStepSeconds, seekStepSeconds)
            VideoPlayerTransportButton(
                onClick = onSeekBackward,
                contentSize = sizes.icon,
                label = seekBackward,
                shortcut = VideoPlayerShortcuts.seekBackward(seekStepSeconds),
            ) {
                Icon(
                    imageVector = seekBackwardIcon(seekStepSeconds),
                    contentDescription = seekBackward,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            val playback = stringResource(if (meansToPlay) MR.strings.action_pause else MR.strings.action_play)
            VideoPlayerTransportButton(
                onClick = onTogglePlayback,
                contentSize = sizes.iconLarge,
                label = playback,
                modifier = Modifier.firstKeyLandsHere(),
                shortcut = VideoPlayerShortcuts.PlayPause,
            ) {
                PlaybackIcon(meansToPlay = meansToPlay, isLoading = isLoading, contentDescription = playback)
            }
            val seekForward =
                pluralStringResource(MR.plurals.anime_playback_seek_forward, seekStepSeconds, seekStepSeconds)
            VideoPlayerTransportButton(
                onClick = onSeekForward,
                contentSize = sizes.icon,
                label = seekForward,
                shortcut = VideoPlayerShortcuts.seekForward(seekStepSeconds),
            ) {
                Icon(
                    imageVector = seekForwardIcon(seekStepSeconds),
                    contentDescription = seekForward,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/**
 * The centre controls' Play or Pause without the rest of them, in the same place and look, for the moment
 * [rememberPlaybackToggleShown] shows it. It can't be pressed: what is under it stays the picture's.
 */
@Composable
internal fun VideoPlayerPlaybackToggleIndicator(meansToPlay: Boolean, isLoading: Boolean) {
    OverlayPill(style = OverlayStyle.Scrim, takesPresses = false) {
        Box(modifier = Modifier.padding(KatariTheme.spacing.l).size(KatariTheme.sizes.iconLarge)) {
            PlaybackIcon(meansToPlay = meansToPlay, isLoading = isLoading, contentDescription = null)
        }
    }
}

/** Loading stands in for Pause, which stays pressable; a stream paused while it loads shows Play. */
@Composable
private fun PlaybackIcon(meansToPlay: Boolean, isLoading: Boolean, contentDescription: String?) {
    if (isLoading && meansToPlay) {
        LoadingIndicator(modifier = Modifier.fillMaxSize(), tone = ContentTone.OnMedia)
    } else {
        Icon(
            imageVector = if (meansToPlay) {
                MaterialSymbols.RoundedFilled.Pause
            } else {
                MaterialSymbols.RoundedFilled.PlayArrow
            },
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

// Material Symbols draws the step inside the arrow, so each offered step has its own icon.
internal fun seekBackwardIcon(stepSeconds: Int): ImageVector = when (stepSeconds) {
    5 -> MaterialSymbols.Rounded.Replay5
    30 -> MaterialSymbols.Rounded.Replay30
    else -> MaterialSymbols.Rounded.Replay10
}

internal fun seekForwardIcon(stepSeconds: Int): ImageVector = when (stepSeconds) {
    5 -> MaterialSymbols.Rounded.Forward5
    30 -> MaterialSymbols.Rounded.Forward30
    else -> MaterialSymbols.Rounded.Forward10
}
