package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.viewer.chrome.ui.pointer.mediaControl
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.roundedfilled.Pause
import app.katari.icons.materialsymbols.roundedfilled.PlayArrow
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.button.IconButtonSize
import app.katari.presentation.kit.focus.firstKeyLandsHere
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerShortcuts
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Play, or Pause while [meansToPlay], in the bar a mouse drives. */
@Composable
internal fun VideoPlayerBarPlayback(meansToPlay: Boolean, onTogglePlayback: () -> Unit) {
    IconButton(
        icon = if (meansToPlay) MaterialSymbols.RoundedFilled.Pause else MaterialSymbols.RoundedFilled.PlayArrow,
        contentDescription = stringResource(if (meansToPlay) MR.strings.action_pause else MR.strings.action_play),
        onClick = onTogglePlayback,
        modifier = Modifier.firstKeyLandsHere().mediaControl(),
        size = IconButtonSize.Large,
        shortcut = VideoPlayerShortcuts.PlayPause,
    )
}
