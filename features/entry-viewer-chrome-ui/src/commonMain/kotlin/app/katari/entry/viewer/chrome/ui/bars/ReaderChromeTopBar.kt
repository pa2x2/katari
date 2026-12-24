package app.katari.entry.viewer.chrome.ui.bars

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolItem
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolsState
import app.katari.entry.viewer.chrome.ui.tools.ViewerTopTools
import app.katari.entry.viewer.chrome.ui.tools.viewerToolPlace
import app.katari.entry.viewer.settings.tools.ViewerToolPlace
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarTitle
import app.katari.presentation.kit.navigation.ViewerPanel
import app.katari.presentation.kit.navigation.ViewerPanelBackdrop
import app.katari.presentation.kit.navigation.ViewerPanelEdge
import app.katari.presentation.kit.pointer.pressable

/**
 * A reader's top panel: the entry's title over [subtitle] (see [viewerSubtitle]), with the reader's [tools] placed
 * there, which an arranging drop anywhere on the panel joins. A press between Back and the tools calls [onOpenTitle],
 * for the details page of the title. While arranging, it opens nothing, and up does what Back does: it ends arranging rather
 * than leaving the reader.
 */
@Composable
fun <T : Enum<T>> ReaderChromeTopBar(
    title: String?,
    onOpenTitle: () -> Unit,
    navigateUp: () -> Unit,
    tools: ViewerToolsState<T>,
    toolItems: List<ViewerToolItem<T>>,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    ViewerPanel(
        edge = ViewerPanelEdge.Top,
        backdrop = ViewerPanelBackdrop.Pages,
        modifier = modifier.viewerToolPlace(tools, ViewerToolPlace.TopBar),
    ) {
        AppBar(
            titleContent = {
                AppBarTitle(
                    title = title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressable(enabled = !tools.arranging, ripple = false, onClick = onOpenTitle),
                    subtitle = subtitle,
                )
            },
            navigateUp = if (tools.arranging) tools::finishArranging else navigateUp,
            actions = { ViewerTopTools(tools, toolItems) },
        )
    }
}
