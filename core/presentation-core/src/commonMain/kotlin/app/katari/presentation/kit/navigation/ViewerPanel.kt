package app.katari.presentation.kit.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import app.katari.presentation.kit.surface.OverlayPanel
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme

/** The edge of a full-screen viewer a [ViewerPanel] floats along. */
enum class ViewerPanelEdge { Top, Bottom }

/**
 * A panel of a full-screen viewer's controls floating over its pages or video, such as a reader's title bar along the
 * top, or its slider and tools along the bottom. Every viewer's panels share this one placement, so a top and a bottom
 * panel line up on every window: centred on the window, as the pages and the picture are, clear of the system bars
 * and of a cutout on either side by a margin, and at most a readable width wide. An [AppBar] or [SearchToolbar] inside
 * draws no fill of its own, the panel's being behind it. [media] marks a player's panels (see [ViewerPanelArea]).
 *
 * [attached] floats on the panel's inner side at its width, such as a return pill above a reader's bottom panel or
 * Search all chapters under its search bar.
 */
@Composable
fun ViewerPanel(
    edge: ViewerPanelEdge,
    modifier: Modifier = Modifier,
    media: Boolean = false,
    attached: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    ViewerPanelArea(edge = edge, modifier = modifier, media = media) {
        if (edge == ViewerPanelEdge.Bottom) attached()
        OverlayPanel(modifier = Modifier.fillMaxWidth()) {
            CompositionLocalProvider(LocalAppBarContainer provides SurfaceContainer.None) {
                Column(content = content)
            }
        }
        if (edge == ViewerPanelEdge.Top) attached()
    }
}

/**
 * The room a [ViewerPanel] along [edge] takes, without the panel: for what stands in for one or lines up with its edge,
 * such as a locked player's Unlock alone where Lock sits in its top panel, or a skip button over its bottom panel's end.
 *
 * [media] is a player's, over video: what floats here keeps the dark theme's colours in a light app too, as video is
 * watched in the dark, so it shows over the picture's black bars and the media content colours read on it.
 */
@Composable
fun ViewerPanelArea(
    edge: ViewerPanelEdge,
    modifier: Modifier = Modifier,
    media: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val outerSide = when (edge) {
        ViewerPanelEdge.Top -> WindowInsetsSides.Top
        ViewerPanelEdge.Bottom -> WindowInsetsSides.Bottom
    }
    val area = @Composable {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(outerSide))
                .viewerSidesPadding()
                .padding(KatariTheme.spacing.m),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = KatariTheme.sizes.readableWidth)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
                content = content,
            )
        }
    }
    if (media) KatariTheme(dark = true, content = area) else area()
}

/**
 * The room a full-screen viewer keeps on its sides for the system bars and a cutout: the larger side's on both, so
 * what floats over the pages or the picture stays centred on the window as they are. [ViewerPanel]s take it; so do
 * controls along a viewer's side, such as a reader's side slider, to line up with them. The side insets count as
 * consumed inside, so an [AppBar] within doesn't keep clear of a cutout a second time.
 */
@Composable
fun Modifier.viewerSidesPadding(): Modifier {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val safeDrawing = WindowInsets.safeDrawing
    val side = with(density) {
        maxOf(safeDrawing.getLeft(density, layoutDirection), safeDrawing.getRight(density, layoutDirection)).toDp()
    }
    return padding(horizontal = side).consumeWindowInsets(safeDrawing.only(WindowInsetsSides.Horizontal))
}
