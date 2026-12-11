package app.katari.presentation.kit.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.surface.OverlayPanel
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme

/** The edge of a full-screen viewer a [ViewerPanel] floats along. */
enum class ViewerPanelEdge { Top, Bottom }

/**
 * A panel of a full-screen viewer's controls floating over its pages or video, such as a reader's title bar along the
 * top, or its slider and tools along the bottom. Every viewer's panels share this one placement, so a top and a bottom
 * panel line up on every window: clear of the system bars and cutouts by a margin, at most a readable width wide and
 * centred. An [AppBar] or [SearchToolbar] inside draws no fill of its own, the panel's being behind it.
 *
 * [attached] floats on the panel's inner side at its width, such as a return pill above a reader's bottom panel or
 * Search all chapters under its search bar.
 */
@Composable
fun ViewerPanel(
    edge: ViewerPanelEdge,
    modifier: Modifier = Modifier,
    attached: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val outerSide = when (edge) {
        ViewerPanelEdge.Top -> WindowInsetsSides.Top
        ViewerPanelEdge.Bottom -> WindowInsetsSides.Bottom
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + outerSide))
            .padding(KatariTheme.spacing.m),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = KatariTheme.sizes.readableWidth)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        ) {
            if (edge == ViewerPanelEdge.Bottom) attached()
            OverlayPanel(modifier = Modifier.fillMaxWidth()) {
                CompositionLocalProvider(LocalAppBarContainer provides SurfaceContainer.None) {
                    Column(content = content)
                }
            }
            if (edge == ViewerPanelEdge.Top) attached()
        }
    }
}
