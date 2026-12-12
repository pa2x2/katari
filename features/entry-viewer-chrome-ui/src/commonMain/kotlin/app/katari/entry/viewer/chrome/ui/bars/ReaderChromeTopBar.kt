package app.katari.entry.viewer.chrome.ui.bars

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.ViewerPanel
import app.katari.presentation.kit.navigation.ViewerPanelBackdrop
import app.katari.presentation.kit.navigation.ViewerPanelEdge

/** A reader's top panel: the entry's title over [subtitle] (see [viewerSubtitle]), with feature-owned actions. */
@Composable
fun ReaderChromeTopBar(
    title: String?,
    navigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    ViewerPanel(edge = ViewerPanelEdge.Top, backdrop = ViewerPanelBackdrop.Pages, modifier = modifier) {
        AppBar(
            title = title,
            subtitle = subtitle,
            navigateUp = navigateUp,
            actions = actions,
        )
    }
}
