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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import app.katari.presentation.kit.surface.OverlayStyle
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.UnclippedOverlayPanel
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalKatariColors

/** The edge of a full-screen viewer a [ViewerPanel] floats along. */
enum class ViewerPanelEdge { Top, Bottom }

/** What a [ViewerPanel] floats over. */
enum class ViewerPanelBackdrop {
    /** A reader's pages: the panel is opaque. */
    Pages,

    /**
     * A video: the panel is see-through, so the picture shows under the controls. The viewer is in a
     * [app.katari.presentation.kit.theme.VideoViewerTheme], as only a dark panel reads over any picture.
     */
    Video,
}

/**
 * A panel of a full-screen viewer's controls floating over its pages or video, such as a reader's title bar along the
 * top, or its slider and tools along the bottom. Every viewer's panels share this one placement, so a top and a bottom
 * panel line up on every window: across the window's width, clear of the system bars and of a cutout on either side by
 * a margin. An [AppBar] or [SearchToolbar] inside draws no fill of its own, the panel's being behind it. The panel
 * follows the theme and is opaque or see-through by its [backdrop]: opaque over pages, or see-through over video, where
 * a soft rim of its own colour sets its text and controls off from the picture. The media content colours inside it are
 * its own, so a player's timeline or volume reads on it as it does straight over video.
 *
 * [attached] floats on the panel's inner side at its width, such as a return pill above a reader's bottom panel or
 * Search all chapters under its search bar.
 */
@Composable
fun ViewerPanel(
    edge: ViewerPanelEdge,
    backdrop: ViewerPanelBackdrop,
    modifier: Modifier = Modifier,
    attached: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    ViewerPanelArea(edge = edge, modifier = modifier) {
        if (edge == ViewerPanelEdge.Bottom) attached()
        val placement = remember { mutableStateOf<LayoutCoordinates?>(null) }
        val style = when (backdrop) {
            ViewerPanelBackdrop.Pages -> OverlayStyle.Chrome
            ViewerPanelBackdrop.Video -> OverlayStyle.VideoChrome
        }
        UnclippedOverlayPanel(style = style, modifier = Modifier.fillMaxWidth().onPlaced { placement.value = it }) {
            val colors = KatariTheme.colors
            val panelColors = remember(colors) { colors.forViewerSurface() }
            CompositionLocalProvider(
                LocalAppBarContainer provides SurfaceContainer.None,
                LocalKatariColors provides panelColors,
                LocalViewerPanelPlacement provides placement,
            ) {
                Column(content = content)
            }
        }
        if (edge == ViewerPanelEdge.Top) attached()
    }
}

/**
 * Where the [ViewerPanel] holding what is composed here lies, null outside one, so what floats out of a control inside,
 * such as a timeline's seek preview, keeps clear of the whole panel rather than of the control alone.
 */
internal val LocalViewerPanelPlacement = staticCompositionLocalOf<State<LayoutCoordinates?>?> { null }

/**
 * The room a [ViewerPanel] along [edge] takes, without the panel: for what stands in for one or lines up with its edge,
 * such as a locked player's Unlock alone where Lock sits in its top panel, or a skip button over its bottom panel's end.
 */
@Composable
fun ViewerPanelArea(
    edge: ViewerPanelEdge,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val outerSide = when (edge) {
        ViewerPanelEdge.Top -> WindowInsetsSides.Top
        ViewerPanelEdge.Bottom -> WindowInsetsSides.Bottom
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(outerSide))
            .viewerSidesPadding()
            .padding(KatariTheme.spacing.m),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
            content = content,
        )
    }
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
