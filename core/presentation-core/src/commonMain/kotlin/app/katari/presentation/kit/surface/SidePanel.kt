package app.katari.presentation.kit.surface

import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.list.LocalRowGroupContainer
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A card docked to the side of the screen over video or pages, such as a player's episode list. It keeps the look of
 * [FloatingPanel]; its width stays wide enough for list rows on a phone without spreading across a tablet. Placement,
 * height and the shade behind it belong to the caller. Row group cards on it take a lighter fill, as on a sheet.
 */
@Composable
fun SidePanel(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    SidePanel(modifier = modifier, fitting = null, content = content)
}

/**
 * A [SidePanel] that grows past its usual width to [fitting], up to [SidePanelWidestFit], such as to hold a line of
 * tabs and buttons in a short window; null keeps the usual width.
 */
@Composable
internal fun SidePanel(
    modifier: Modifier,
    fitting: Dp?,
    content: @Composable () -> Unit,
) {
    val maxWidth = fitting?.coerceIn(SidePanelMaxWidth, SidePanelWidestFit) ?: SidePanelMaxWidth
    androidx.compose.material3.Surface(
        modifier = modifier.widthIn(min = SidePanelMinWidth, max = maxWidth),
        shape = KatariTheme.shapes.extraLarge,
        color = KatariTheme.colors.surfaceContainerHigh,
        contentColor = KatariTheme.colors.onSurface,
        shadowElevation = SidePanelShadow,
    ) {
        CompositionLocalProvider(LocalRowGroupContainer provides SurfaceContainer.Highest, content = content)
    }
}

private val SidePanelMinWidth = 280.dp

private val SidePanelMaxWidth = 340.dp

// Leaves a phone held sideways more than half its width for what the panel is over
private val SidePanelWidestFit = 480.dp

private val SidePanelShadow = 8.dp
