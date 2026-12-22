package app.katari.presentation.kit.surface

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Fills a row while it is [selected], such as an entry picked for a bulk action. What the row holds learns it sits on
 * the selection's fill, as in a selected [Surface], so a ring around a cover tucked into a still keeps to that fill.
 */
@Composable
internal fun SelectionFill(selected: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        container = if (selected) SurfaceContainer.Selected else SurfaceContainer.None,
        content = content,
    )
}

/** Tells [content] it sits on the selection's fill while [selected], where something else draws that fill. */
@Composable
internal fun OnSelectionFill(selected: Boolean, content: @Composable () -> Unit) {
    val container = if (selected) SurfaceContainer.Selected else SurfaceContainer.None
    OnContainerFill(container) { ContentOn(container, content) }
}
