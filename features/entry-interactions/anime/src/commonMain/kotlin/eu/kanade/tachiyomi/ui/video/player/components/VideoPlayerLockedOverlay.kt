package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.player.tools.PlayerTool
import app.katari.entry.viewer.chrome.ui.pointer.mediaControl
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolItem
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolsState
import app.katari.entry.viewer.chrome.ui.tools.ViewerTopToolsHeld
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.LockOpen
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.button.IconButtonSize
import app.katari.presentation.kit.focus.firstKeyLandsHere
import app.katari.presentation.kit.navigation.ViewerPanelArea
import app.katari.presentation.kit.navigation.ViewerPanelEdge
import app.katari.presentation.kit.surface.OverlayPill
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The locked controls: Unlock alone on a pill of its own, where Lock sits in the top panel, or at the panel's end where
 * Lock is placed elsewhere; only the skip button shows besides it.
 */
@Composable
internal fun VideoPlayerLockedOverlay(
    onUnlock: () -> Unit,
    tools: ViewerToolsState<PlayerTool>,
    toolItems: List<ViewerToolItem<PlayerTool>>,
    modifier: Modifier = Modifier,
) {
    ViewerPanelArea(edge = ViewerPanelEdge.Top, modifier = modifier) {
        VideoPlayerTopBarRow(horizontalArrangement = Arrangement.End) {
            ViewerTopToolsHeld(tools, toolItems, kept = PlayerTool.Lock, size = IconButtonSize.Large) {
                OverlayPill {
                    IconButton(
                        icon = MaterialSymbols.Rounded.LockOpen,
                        contentDescription = stringResource(MR.strings.anime_playback_unlock_controls),
                        onClick = onUnlock,
                        modifier = Modifier.firstKeyLandsHere().mediaControl(),
                        size = IconButtonSize.Large,
                    )
                }
            }
        }
    }
}
