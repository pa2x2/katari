package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.player.tools.PlayerTool
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolItem
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolsState
import app.katari.entry.viewer.chrome.ui.tools.ViewerTopTools
import app.katari.entry.viewer.chrome.ui.tools.viewerToolPlace
import app.katari.entry.viewer.settings.tools.ViewerToolPlace
import app.katari.presentation.kit.button.IconButtonSize
import app.katari.presentation.kit.navigation.ViewerPanel
import app.katari.presentation.kit.navigation.ViewerPanelBackdrop
import app.katari.presentation.kit.navigation.ViewerPanelEdge
import app.katari.presentation.kit.theme.KatariTheme

/**
 * The player's top panel: back, the title and episode, and the player's [tools] placed there, which an arranging drop
 * anywhere on the panel joins.
 */
@Composable
internal fun VideoPlayerTopBar(
    videoTitle: String,
    episodeName: String,
    onOpenTitle: () -> Unit,
    onBack: () -> Unit,
    tools: ViewerToolsState<PlayerTool>,
    toolItems: List<ViewerToolItem<PlayerTool>>,
    modifier: Modifier = Modifier,
) {
    ViewerPanel(
        edge = ViewerPanelEdge.Top,
        backdrop = ViewerPanelBackdrop.Video,
        modifier = modifier.viewerToolPlace(tools, ViewerToolPlace.TopBar),
    ) {
        VideoPlayerTopBarRow {
            VideoPlayerHeading(
                videoTitle = videoTitle,
                episodeName = episodeName,
                onOpenTitle = onOpenTitle.takeUnless { tools.arranging },
                // While arranging, back drops the changes, as Back does, rather than leave the player
                onBack = if (tools.arranging) tools::cancelArranging else onBack,
                modifier = Modifier.weight(1f),
            )
            ViewerTopTools(tools, toolItems, size = IconButtonSize.Large)
        }
    }
}

/** The top panel's row, which the locked controls repeat without the panel so Unlock stays where Lock was. */
@Composable
internal fun VideoPlayerTopBarRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(KatariTheme.spacing.xs),
        horizontalArrangement = horizontalArrangement,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
