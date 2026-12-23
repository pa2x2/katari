package app.katari.entry.viewer.chrome.ui.bars

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolItem
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolRow
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolsState
import app.katari.entry.viewer.chrome.ui.tools.arrangingNeedsRoom
import app.katari.entry.viewer.chrome.ui.tools.viewerToolPlace
import app.katari.entry.viewer.settings.tools.ViewerToolPlace
import app.katari.presentation.kit.navigation.ViewerPanel
import app.katari.presentation.kit.navigation.ViewerPanelBackdrop
import app.katari.presentation.kit.navigation.ViewerPanelEdge

/**
 * A reader's bottom panel: [position], its slider, over the row of its [tools] placed there, which an arranging drop
 * anywhere on the panel joins. [attached] floats above the panel, such as a return pill. Where arranging is short of
 * room ([arrangingNeedsRoom]), only the row stays.
 */
@Composable
fun <T : Enum<T>> ReaderChromeBottomBar(
    tools: ViewerToolsState<T>,
    toolItems: List<ViewerToolItem<T>>,
    modifier: Modifier = Modifier,
    attached: @Composable ColumnScope.() -> Unit = {},
    position: (@Composable () -> Unit)? = null,
) {
    val onlyTools = tools.arrangingNeedsRoom()
    ViewerPanel(
        edge = ViewerPanelEdge.Bottom,
        backdrop = ViewerPanelBackdrop.Pages,
        modifier = modifier.viewerToolPlace(tools, ViewerToolPlace.BottomRow),
        attached = if (onlyTools) ({}) else attached,
    ) {
        if (!onlyTools) position?.invoke()
        ViewerToolRow(tools, toolItems)
    }
}
